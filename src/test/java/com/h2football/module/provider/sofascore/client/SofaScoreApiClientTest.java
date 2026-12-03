package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreApiClientTest {
  private SofaScoreBrowserSessionManager sessions;
  private SofaScoreSession session;
  private SofaScoreApiClient client;

  @BeforeEach
  void setUp() {
    sessions = mock(SofaScoreBrowserSessionManager.class);
    session = mock(SofaScoreSession.class);
    client = new SofaScoreApiClient(sessions, new ObjectMapper());
    when(sessions.getSession()).thenReturn(session);
    when(session.isActive()).thenReturn(true);
  }

  @Test
  void getSessionDelegatesToCentralSessionManager() {
    assertThat(client.getSession()).isSameAs(session);
  }

  @Test
  void fetchDeserializesJsonFromTheProvidedSession() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(200, "{\"value\":\"ok\"}"));

    Payload payload = client.fetch(session, "/api/v1/example", Payload.class);

    assertThat(payload.value).isEqualTo("ok");
  }

  @Test
  void fetchRejectsNonSuccessfulHttpStatus() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"));

    assertThatThrownBy(() -> client.fetch(session, "/api/v1/example", Payload.class))
        .isInstanceOf(SofaScoreFetchException.class)
        .hasMessageContaining("HTTP 503");
  }

  static class Payload {
    public String value;
  }
}
