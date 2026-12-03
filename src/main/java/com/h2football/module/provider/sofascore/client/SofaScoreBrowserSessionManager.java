package com.h2football.module.provider.sofascore.client;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import com.microsoft.playwright.Browser;
import com.microsoft.playwright.BrowserContext;
import com.microsoft.playwright.BrowserType;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Playwright;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreBrowserSessionManager {
  private static final Logger log = LoggerFactory.getLogger(SofaScoreBrowserSessionManager.class);
  private final SofaScoreProperties properties;
  private final ThreadLocal<Page> activeSessionPage = new ThreadLocal<>();
  private final ScheduledExecutorService idleCleanupExecutor;
  private Playwright playwright;
  private BrowserContext context;
  private Page managedPage;
  private SofaScoreSessionImpl managedSession;
  private long lastActivityAtMillis;

  public SofaScoreBrowserSessionManager(SofaScoreProperties properties) {
    this.properties = properties;
    this.idleCleanupExecutor =
        Executors.newSingleThreadScheduledExecutor(
            runnable -> {
              Thread thread = new Thread(runnable, "sofascore-session-idle-cleanup");
              thread.setDaemon(true);
              return thread;
            });
    long idleTimeoutMillis = properties.getSessionIdleTimeoutMillis();
    if (idleTimeoutMillis > 0) {
      long cleanupIntervalMillis = Math.max(1_000L, Math.min(30_000L, idleTimeoutMillis / 4));
      idleCleanupExecutor.scheduleWithFixedDelay(
          this::closeIdleSessionSafely,
          cleanupIntervalMillis,
          cleanupIntervalMillis,
          TimeUnit.MILLISECONDS);
    }
  }

  /**
   * Returns the single application-managed SofaScore session.
   *
   * <p>The session is created lazily, reused by every caller, and recreated when its Page is no
   * longer active or its idle timeout has elapsed. Callers must not close the returned session.
   */
  public synchronized SofaScoreSession getSession() {
    if (!properties.isEnabled()) {
      throw new IllegalStateException("SofaScore provider is disabled");
    }

    if (managedSession != null && managedSession.isActive()) {
      if (!isIdleExpired()) {
        touchSession();
        return managedSession;
      }
      closeManagedSession();
    } else {
      closeManagedSession();
    }

    managedSession = createManagedSession();
    touchSession();
    return managedSession;
  }

  /** Runs legacy Page-based provider operations on the same centrally managed Page. */
  public synchronized <T> T withSession(Function<Page, T> action) {
    getSession();
    Page currentPage = managedPage;
    activeSessionPage.set(currentPage);
    touchSession();
    try {
      return action.apply(currentPage);
    } finally {
      touchSession();
      activeSessionPage.remove();
    }
  }

  /**
   * Executes a Page-based provider operation on the shared Page.
   *
   * <p>Legacy page-capture operations may still navigate to their required SofaScore route, but
   * they no longer create independent Pages. A failed operation invalidates the Page and retries
   * once with a newly initialized shared session.
   */
  public synchronized <T> T withPage(Function<Page, T> action) {
    if (!properties.isEnabled()) {
      throw new IllegalStateException("SofaScore provider is disabled");
    }
    Page sessionPage = activeSessionPage.get();
    if (sessionPage != null && !sessionPage.isClosed()) {
      touchSession();
      return action.apply(sessionPage);
    }

    for (int attempt = 1; attempt <= 2; attempt++) {
      try {
        return withSession(action);
      } catch (Exception exception) {
        if (attempt == 2) {
          throw new SofaScoreFetchException("SofaScore browser session failed", exception);
        }
        log.warn("SofaScore page operation failed; rebuilding the shared Page before retry", exception);
        closeManagedSession();
      }
    }
    throw new IllegalStateException("Unreachable browser retry state");
  }

  protected SofaScoreSessionImpl createManagedSession() {
    ensureBrowser();
    Page page = context.newPage();
    try {
      String homePage = properties.getWebUrl().replaceAll("/+$", "") + "/football";
      page.navigate(
          homePage,
          new Page.NavigateOptions()
              .setWaitUntil(
                  com.microsoft.playwright.options.WaitUntilState.DOMCONTENTLOADED)
              .setTimeout(properties.getNavigationTimeoutMillis()));
      managedPage = page;
      return new SofaScoreSessionImpl(
          page,
          properties.getResponseTimeoutMillis(),
          this,
          this::touchSession);
    } catch (Exception exception) {
      closePage(page);
      throw new SofaScoreFetchException("Could not initialize SofaScore API session", exception);
    }
  }

  private boolean isIdleExpired() {
    long idleTimeoutMillis = properties.getSessionIdleTimeoutMillis();
    return idleTimeoutMillis > 0
        && System.currentTimeMillis() - lastActivityAtMillis >= idleTimeoutMillis;
  }

  private void touchSession() {
    lastActivityAtMillis = System.currentTimeMillis();
  }

  private synchronized void closeIdleSessionSafely() {
    try {
      if (managedSession != null && isIdleExpired()) {
        log.info(
            "Closing idle SofaScore session after {} ms",
            properties.getSessionIdleTimeoutMillis());
        closeManagedSession();
      }
    } catch (Exception exception) {
      log.warn("Could not close idle SofaScore session cleanly", exception);
    }
  }

  private void closeManagedSession() {
    if (managedSession != null) {
      managedSession.closeFromManager();
      managedSession = null;
    }
    managedPage = null;
  }

  private void closePage(Page page) {
    if (page == null) {
      return;
    }
    try {
      if (!page.isClosed()) {
        page.close();
      }
    } catch (Exception exception) {
      log.debug("Unable to close browser page cleanly", exception);
    }
  }

  private void ensureBrowser() {
    if (isBrowserHealthy()) {
      return;
    }
    shutdownResources();
    launchBrowser();
  }

  private boolean isBrowserHealthy() {
    if (playwright == null || context == null) {
      return false;
    }
    try {
      Browser browser = context.browser();
      if (browser != null && !browser.isConnected()) {
        return false;
      }
      context.pages();
      return true;
    } catch (Exception exception) {
      log.debug("Existing browser session is unhealthy", exception);
      return false;
    }
  }

  private void launchBrowser() {
    try {
      Path userDataDir =
          Paths.get(System.getProperty("user.dir"), properties.getProfileDirectory());
      playwright = Playwright.create();
      BrowserType.LaunchPersistentContextOptions options =
          new BrowserType.LaunchPersistentContextOptions()
              .setChannel(properties.getBrowserChannel())
              .setHeadless(properties.isHeadless())
              .setIgnoreDefaultArgs(List.of("--enable-automation"))
              .setArgs(
                  Arrays.asList(
                      "--disable-blink-features=AutomationControlled",
                      "--no-first-run",
                      "--no-default-browser-check",
                      "--start-maximized"))
              .setViewportSize(null);
      context = playwright.chromium().launchPersistentContext(userDataDir, options);
      context.addInitScript(
          "Object.defineProperty(navigator, 'webdriver', { get: () => undefined });");
      log.info("SofaScore browser context started");
    } catch (Exception exception) {
      shutdownResources();
      throw new SofaScoreFetchException(
          "Could not initialize SofaScore browser session", exception);
    }
  }

  private void shutdownResources() {
    closeManagedSession();
    if (context != null) {
      try {
        context.close();
      } catch (Exception exception) {
        log.debug("Browser context close failed or context already closed", exception);
      } finally {
        context = null;
      }
    }
    if (playwright != null) {
      try {
        playwright.close();
      } catch (Exception exception) {
        log.debug("Playwright close failed", exception);
      } finally {
        playwright = null;
      }
    }
  }

  @PreDestroy
  public synchronized void shutdown() {
    idleCleanupExecutor.shutdownNow();
    shutdownResources();
  }
}
