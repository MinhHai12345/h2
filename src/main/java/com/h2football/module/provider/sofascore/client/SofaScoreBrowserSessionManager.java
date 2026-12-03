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
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class SofaScoreBrowserSessionManager {
  private static final Logger log = LoggerFactory.getLogger(SofaScoreBrowserSessionManager.class);
  private final SofaScoreProperties properties;
  private Playwright playwright;
  private BrowserContext context;
  private final ThreadLocal<Page> activeSessionPage = new ThreadLocal<>();

  public SofaScoreBrowserSessionManager(SofaScoreProperties properties) {
    this.properties = properties;
  }

  /**
   * Opens an independently managed page backed by the shared persistent browser context.
   * The returned session owns and closes its page; the browser context remains application-managed.
   */
  public synchronized SofaScoreSession openSession() {
    if (!properties.isEnabled()) {
      throw new IllegalStateException("SofaScore provider is disabled");
    }
    try {
      ensureBrowser();
      Page page = context.newPage();
      SofaScoreSession session =
          new SofaScoreSessionImpl(page, properties.getResponseTimeoutMillis(), this);
      try {
        String homePage = properties.getWebUrl().replaceAll("/+$", "") + "/football";
        page.navigate(
            homePage,
            new Page.NavigateOptions()
                .setWaitUntil(com.microsoft.playwright.options.WaitUntilState.DOMCONTENTLOADED)
                .setTimeout(properties.getNavigationTimeoutMillis()));
        return session;
      } catch (Exception exception) {
        session.close();
        throw exception;
      }
    } catch (Exception exception) {
      throw new SofaScoreFetchException("Could not open SofaScore API session", exception);
    }
  }

  public synchronized <T> T withSession(Function<Page, T> action) {
    Page currentPage = activeSessionPage.get();
    if (currentPage != null) {
      return action.apply(currentPage);
    }
    return withPage(
        page -> {
          activeSessionPage.set(page);
          try {
            return action.apply(page);
          } finally {
            activeSessionPage.remove();
          }
        });
  }

  public synchronized <T> T withPage(Function<Page, T> action) {
    if (!properties.isEnabled()) throw new IllegalStateException("SofaScore provider is disabled");
    Page sessionPage = activeSessionPage.get();
    if (sessionPage != null && !sessionPage.isClosed()) return action.apply(sessionPage);
    for (int attempt = 1; attempt <= 2; attempt++) {
      Page page = null;
      try {
        ensureBrowser();
        page = context.newPage();
        return action.apply(page);
      } catch (Exception exception) {
        if (attempt == 2) throw new SofaScoreFetchException("SofaScore browser session failed", exception);
        log.warn("Browser session failed; rebuilding browser session before retry", exception);
        shutdownResources();
      } finally {
        closePage(page);
      }
    }
    throw new IllegalStateException("Unreachable browser retry state");
  }

  private void closePage(Page page) {
    if (page == null) return;
    try {
      if (!page.isClosed()) page.close();
    } catch (Exception exception) {
      log.debug("Unable to close browser page cleanly", exception);
    }
  }

  private void ensureBrowser() {
    if (isBrowserHealthy()) return;
    shutdownResources();
    launchBrowser();
  }

  private boolean isBrowserHealthy() {
    if (playwright == null || context == null) return false;
    try {
      Browser browser = context.browser();
      if (browser != null && !browser.isConnected()) return false;
      context.pages();
      return true;
    } catch (Exception exception) {
      log.debug("Existing browser session is unhealthy", exception);
      return false;
    }
  }

  private void launchBrowser() {
    try {
      Path userDataDir = Paths.get(System.getProperty("user.dir"), properties.getProfileDirectory());
      playwright = Playwright.create();
      BrowserType.LaunchPersistentContextOptions options =
          new BrowserType.LaunchPersistentContextOptions()
              .setChannel(properties.getBrowserChannel())
              .setHeadless(properties.isHeadless())
              .setIgnoreDefaultArgs(List.of("--enable-automation"))
              .setArgs(Arrays.asList("--disable-blink-features=AutomationControlled", "--no-first-run",
                  "--no-default-browser-check", "--start-maximized"))
              .setViewportSize(null);
      context = playwright.chromium().launchPersistentContext(userDataDir, options);
      context.addInitScript("Object.defineProperty(navigator, 'webdriver', { get: () => undefined });");
      log.info("SofaScore browser session started");
    } catch (Exception exception) {
      shutdownResources();
      throw new SofaScoreFetchException("Could not initialize SofaScore browser session", exception);
    }
  }

  private void shutdownResources() {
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
    shutdownResources();
  }
}
