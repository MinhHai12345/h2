package com.h2football.module.provider.sofascore.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.SofaScoreProperties;
import com.h2football.module.provider.sofascore.client.SofaScoreSession.SofaScoreApiResponse;
import java.net.URI;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** Fetches SofaScore endpoints through the application-wide managed session. */
@Component
public class SofaScoreApiClient {
  private static final Logger log = LoggerFactory.getLogger(SofaScoreApiClient.class);
  private final SofaScoreBrowserSessionManager sessions;
  private final ObjectMapper objectMapper;
  private final SofaScoreProperties properties;
  private final SofaScoreProviderResilience resilience;

  @Autowired
  public SofaScoreApiClient(
      SofaScoreBrowserSessionManager sessions,
      ObjectMapper objectMapper,
      SofaScoreProperties properties,
      SofaScoreProviderResilience resilience) {
    this.sessions = sessions;
    this.objectMapper = objectMapper;
    this.properties = properties;
    this.resilience = resilience;
  }

  /** Returns the shared session; the caller must not close or otherwise manage its lifecycle. */
  public SofaScoreSession getSession() {
    return sessions.getSession();
  }

  /**
   * @deprecated Use {@link #getSession()} because sessions are shared and manager-owned.
   */
  @Deprecated(forRemoval = false)
  public SofaScoreSession openSession() {
    return getSession();
  }

  public SofaScoreApiResponse fetchRaw(SofaScoreSession session, String endpoint) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    return resilience.execute(() -> fetchWithRetry(() -> session.fetch(endpoint), endpoint));
  }

  public <T> T fetch(SofaScoreSession session, String endpoint, Class<T> responseType) {
    return fetch(session, endpoint, responseType, null);
  }

  /** Executes page navigation and API retrieval as one serialized browser operation. */
  public <T> T fetch(
      SofaScoreSession session,
      SofaScorePageSpec pageSpec,
      String endpoint,
      Class<T> responseType) {
    return fetch(session, pageSpec, endpoint, responseType, null);
  }

  public <T> T fetch(
      SofaScoreSession session,
      SofaScorePageSpec pageSpec,
      String endpoint,
      Class<T> responseType,
      Supplier<T> notFoundFallback) {
    validateFetchArguments(session, responseType);
    if (pageSpec == null) throw new IllegalArgumentException("pageSpec must not be null");
    String responseUrl = URI.create(pageSpec.loadPageUrl()).resolve(endpoint).toString();
    boolean endpointAllowed =
        pageSpec.endpoints().stream().anyMatch(spec -> spec.matches(responseUrl));
    if (!endpointAllowed) {
      throw new IllegalArgumentException(
          "Endpoint is not allowed by the selected SofaScore page specification: " + endpoint);
    }
    SofaScoreApiResponse response =
        resilience.execute(() -> fetchWithRetry(() -> session.fetch(pageSpec, endpoint), endpoint));
    return deserialize(response, endpoint, responseType, notFoundFallback);
  }

  public <T> T fetch(
      SofaScoreSession session,
      String endpoint,
      Class<T> responseType,
      Supplier<T> notFoundFallback) {
    validateFetchArguments(session, responseType);
    return deserialize(fetchRaw(session, endpoint), endpoint, responseType, notFoundFallback);
  }

  private void validateFetchArguments(SofaScoreSession session, Class<?> responseType) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    if (responseType == null) throw new IllegalArgumentException("responseType must not be null");
  }

  private SofaScoreApiResponse fetchWithRetry(
      Supplier<SofaScoreApiResponse> request, String endpoint) {
    int maxAttempts = Math.max(1, properties.getRequestMaxAttempts());
    SofaScoreFetchException lastFailure = null;
    for (int attempt = 1; attempt <= maxAttempts; attempt++) {
      try {
        SofaScoreApiResponse response = request.get();
        if (!isRetryableStatus(response.status()) || attempt == maxAttempts) {
          return response;
        }
        log.warn(
            "SofaScore endpoint {} returned transient HTTP {}; retrying attempt {}/{}",
            endpoint,
            response.status(),
            attempt + 1,
            maxAttempts);
      } catch (SofaScoreFetchException exception) {
        lastFailure = exception;
        if (attempt == maxAttempts) throw exception;
        log.warn(
            "SofaScore endpoint {} failed during browser retrieval; retrying attempt {}/{}",
            endpoint,
            attempt + 1,
            maxAttempts,
            exception);
      }
      resilience.recordRetry();
      pauseBeforeRetry(endpoint, attempt);
    }
    if (lastFailure != null) throw lastFailure;
    throw new SofaScoreFetchException(
        "SofaScore request retry loop ended unexpectedly: " + endpoint);
  }

  private boolean isRetryableStatus(int status) {
    return status == 429 || (status >= 500 && status < 600);
  }

  private void pauseBeforeRetry(String endpoint, int failedAttempt) {
    long baseDelay = Math.max(0, properties.getRequestRetryBackoffMillis());
    long maxDelay = Math.max(0, properties.getRequestRetryMaxBackoffMillis());
    long multiplier = 1L << Math.min(failedAttempt - 1, 20);
    long delay = baseDelay >= maxDelay / multiplier ? maxDelay : baseDelay * multiplier;
    if (delay == 0) return;
    try {
      Thread.sleep(delay);
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new SofaScoreFetchException(
          "Interrupted while waiting to retry SofaScore endpoint " + endpoint, exception);
    }
  }

  private <T> T deserialize(
      SofaScoreApiResponse response,
      String endpoint,
      Class<T> responseType,
      Supplier<T> notFoundFallback) {
    if (response.status() == 404 && notFoundFallback != null) return notFoundFallback.get();
    if (response.status() < 200 || response.status() >= 300) {
      throw new SofaScoreFetchException(
          "SofaScore endpoint returned HTTP " + response.status() + ": " + endpoint);
    }
    try {
      return objectMapper.readValue(response.body(), responseType);
    } catch (Exception exception) {
      throw new SofaScoreFetchException(
          "Failed to deserialize SofaScore endpoint " + endpoint, exception);
    }
  }
}
