package com.h2football.module.provider.sofascore.client;

import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.WaitUntilState;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Playwright-backed implementation of the centrally managed SofaScore API session. */
class SofaScoreSessionImpl implements SofaScoreSession {
  private static final Logger log = LoggerFactory.getLogger(SofaScoreSessionImpl.class);
  private static final String FETCH_SCRIPT =
      """
      async ({ endpoint, timeoutMillis }) => {
        const controller = new AbortController();
        const timeout = setTimeout(() => controller.abort(), timeoutMillis);
        try {
          const response = await fetch(endpoint, {
            method: 'GET',
            credentials: 'include',
            headers: { 'Accept': 'application/json' },
            signal: controller.signal
          });
          return { status: response.status, body: await response.text() };
        } finally {
          clearTimeout(timeout);
        }
      }
      """;

  private final Page page;
  private final int requestTimeoutMillis;
  private final int navigationTimeoutMillis;
  private final Object browserLock;
  private final Runnable activityCallback;
  private boolean closed;

  SofaScoreSessionImpl(
      Page page, int requestTimeoutMillis, Object browserLock, Runnable activityCallback) {
    this(page, requestTimeoutMillis, 60_000, browserLock, activityCallback);
  }

  SofaScoreSessionImpl(
      Page page,
      int requestTimeoutMillis,
      int navigationTimeoutMillis,
      Object browserLock,
      Runnable activityCallback) {
    this.page = page;
    this.requestTimeoutMillis = requestTimeoutMillis;
    this.navigationTimeoutMillis = navigationTimeoutMillis;
    this.browserLock = browserLock;
    this.activityCallback = activityCallback;
  }

  @Override
  public void prepare(SofaScorePageSpec pageSpec) {
    validatePageSpec(pageSpec);
    synchronized (browserLock) {
      prepareLocked(pageSpec);
    }
  }

  @Override
  public SofaScoreApiResponse fetch(String endpoint) {
    validateEndpoint(endpoint);
    synchronized (browserLock) {
      return fetchLocked(endpoint);
    }
  }

  @Override
  public SofaScoreApiResponse fetch(SofaScorePageSpec pageSpec, String endpoint) {
    validatePageSpec(pageSpec);
    validateEndpoint(endpoint);
    synchronized (browserLock) {
      // Keep navigation and fetch atomic so another job cannot replace the page in between.
      prepareLocked(pageSpec);
      return fetchLocked(endpoint);
    }
  }

  private void prepareLocked(SofaScorePageSpec pageSpec) {
    if (!isActive()) {
      throw new SofaScoreFetchException("Cannot navigate an inactive SofaScore session");
    }
    try {
      log.debug("Loading SofaScore data page {}", pageSpec.loadPageUrl());
      page.navigate(
          pageSpec.loadPageUrl(),
          new Page.NavigateOptions()
              .setWaitUntil(WaitUntilState.LOAD)
              .setTimeout(navigationTimeoutMillis));
      Object readyState = page.evaluate("() => document.readyState");
      if (!"complete".equals(readyState)) {
        throw new SofaScoreFetchException(
            "SofaScore page did not finish loading: " + pageSpec.loadPageUrl());
      }
      activityCallback.run();
    } catch (SofaScoreFetchException exception) {
      throw exception;
    } catch (Exception exception) {
      throw new SofaScoreFetchException(
          "Could not load SofaScore data page " + pageSpec.loadPageUrl(), exception);
    }
  }

  @SuppressWarnings("unchecked")
  private SofaScoreApiResponse fetchLocked(String endpoint) {
    if (!isActive()) {
      throw new SofaScoreFetchException("Failed to fetch SofaScore endpoint " + endpoint);
    }
    try {
      Map<String, Object> result =
          (Map<String, Object>)
              page.evaluate(
                  FETCH_SCRIPT,
                  Map.of("endpoint", endpoint, "timeoutMillis", requestTimeoutMillis));
      activityCallback.run();
      return new SofaScoreApiResponse(
          ((Number) result.get("status")).intValue(), (String) result.get("body"));
    } catch (Exception exception) {
      throw new SofaScoreFetchException(
          "Failed to fetch SofaScore endpoint " + endpoint, exception);
    }
  }

  private static void validatePageSpec(SofaScorePageSpec pageSpec) {
    if (pageSpec == null) throw new IllegalArgumentException("pageSpec must not be null");
  }

  private static void validateEndpoint(String endpoint) {
    if (endpoint == null
        || endpoint.isBlank()
        || !endpoint.startsWith("/")
        || endpoint.startsWith("//")) {
      throw new IllegalArgumentException("endpoint must be a non-empty SofaScore-relative path");
    }
  }

  @Override
  public boolean isActive() {
    synchronized (browserLock) {
      if (closed) return false;
      try {
        return !page.isClosed();
      } catch (Exception exception) {
        return false;
      }
    }
  }

  void closeFromManager() {
    synchronized (browserLock) {
      if (closed) return;
      closed = true;
      try {
        if (!page.isClosed()) page.close();
      } catch (Exception exception) {
        log.debug("Unable to close managed SofaScore page cleanly", exception);
      }
    }
  }
}
