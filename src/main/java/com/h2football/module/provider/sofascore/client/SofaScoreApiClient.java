package com.h2football.module.provider.sofascore.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.client.SofaScoreSession.SofaScoreApiResponse;
import java.net.URI;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;

/** Fetches SofaScore endpoints through the application-wide managed session. */
@Component
public class SofaScoreApiClient {
  private final SofaScoreBrowserSessionManager sessions;
  private final ObjectMapper objectMapper;

  public SofaScoreApiClient(
      SofaScoreBrowserSessionManager sessions,
      ObjectMapper objectMapper) {
    this.sessions = sessions;
    this.objectMapper = objectMapper;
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
    return session.fetch(endpoint);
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
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    if (pageSpec == null) throw new IllegalArgumentException("pageSpec must not be null");
    if (responseType == null) throw new IllegalArgumentException("responseType must not be null");
    String responseUrl = URI.create(pageSpec.loadPageUrl()).resolve(endpoint).toString();
    boolean endpointAllowed =
        pageSpec.endpoints().stream().anyMatch(spec -> spec.matches(responseUrl));
    if (!endpointAllowed) {
      throw new IllegalArgumentException(
          "Endpoint is not allowed by the selected SofaScore page specification: " + endpoint);
    }
    return deserialize(
        session.fetch(pageSpec, endpoint), endpoint, responseType, notFoundFallback);
  }

  public <T> T fetch(
      SofaScoreSession session,
      String endpoint,
      Class<T> responseType,
      Supplier<T> notFoundFallback) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    if (responseType == null) {
      throw new IllegalArgumentException("responseType must not be null");
    }
    return deserialize(fetchRaw(session, endpoint), endpoint, responseType, notFoundFallback);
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
