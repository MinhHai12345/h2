package com.h2football.module.provider.sofascore.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.client.SofaScoreSession.SofaScoreApiResponse;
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
    SofaScoreApiResponse response = fetchRaw(session, endpoint);
    if (response.status() == 404 && notFoundFallback != null) {
      return notFoundFallback.get();
    }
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
