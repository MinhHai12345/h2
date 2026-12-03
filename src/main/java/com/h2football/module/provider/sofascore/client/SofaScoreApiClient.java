package com.h2football.module.provider.sofascore.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.client.SofaScoreSession.SofaScoreApiResponse;
import org.springframework.stereotype.Component;

/** Opens reusable browser sessions and provides typed JSON deserialization. */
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

  /** Opens a reusable session initialized on the default football route. */
  public SofaScoreSession openSession() {
    return sessions.openSession();
  }

  public SofaScoreSession.SofaScoreApiResponse fetchRaw(
      SofaScoreSession session, String endpoint) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    return session.fetch(endpoint);
  }

  public <T> T fetch(SofaScoreSession session, String endpoint, Class<T> responseType) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    if (responseType == null) {
      throw new IllegalArgumentException("responseType must not be null");
    }
    SofaScoreApiResponse response = fetchRaw(session, endpoint);
    if (response.status() < 200 || response.status() >= 300) {
      throw new SofaScoreFetchException(
          "SofaScore endpoint returned HTTP " + response.status() + ": " + endpoint);
    }
    try {
      return objectMapper.readValue(response.body(), responseType);
    } catch (Exception exception) {
      throw new SofaScoreFetchException("Failed to deserialize SofaScore endpoint " + endpoint, exception);
    }
  }
}
