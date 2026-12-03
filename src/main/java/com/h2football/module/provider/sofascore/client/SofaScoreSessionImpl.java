package com.h2football.module.provider.sofascore.client;

import com.microsoft.playwright.Page;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Playwright-backed implementation of a reusable SofaScore API session. */
final class SofaScoreSessionImpl implements SofaScoreSession {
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
          return {
            status: response.status,
            body: await response.text()
          };
        } finally {
          clearTimeout(timeout);
        }
      }
      """;

  private final Page page;
  private final int requestTimeoutMillis;
  private boolean closed;

  SofaScoreSessionImpl(Page page, int requestTimeoutMillis) {
    this.page = page;
    this.requestTimeoutMillis = requestTimeoutMillis;
  }

  Page page() {
    return page;
  }

  @Override
  @SuppressWarnings("unchecked")
  public synchronized SofaScoreApiResponse fetch(String endpoint) {
    if (!isActive()) {
      throw new IllegalStateException("SofaScore session is closed");
    }
    if (endpoint == null || endpoint.isBlank()) {
      throw new IllegalArgumentException("endpoint must not be blank");
    }
    try {
      Map<String, Object> result =
          (Map<String, Object>)
              page.evaluate(
                  FETCH_SCRIPT,
                  Map.of("endpoint", endpoint, "timeoutMillis", requestTimeoutMillis));
      return new SofaScoreApiResponse(
          ((Number) result.get("status")).intValue(), (String) result.get("body"));
    } catch (Exception exception) {
      throw new SofaScoreFetchException("Failed to fetch SofaScore endpoint " + endpoint, exception);
    }
  }

  @Override
  public synchronized boolean isActive() {
    return !closed && !page.isClosed();
  }

  @Override
  public synchronized void close() {
    if (closed) {
      return;
    }
    closed = true;
    try {
      if (!page.isClosed()) {
        page.close();
      }
    } catch (Exception exception) {
      log.debug("Unable to close SofaScore session page cleanly", exception);
    }
  }
}
