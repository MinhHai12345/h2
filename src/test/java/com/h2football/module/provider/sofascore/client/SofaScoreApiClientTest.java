package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.SofaScoreProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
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
    SofaScoreProperties properties = new SofaScoreProperties();
    properties.setRequestRetryBackoffMillis(0);
    client =
        new SofaScoreApiClient(
            sessions,
            new ObjectMapper(),
            properties,
            new SofaScoreProviderResilience(properties, new SimpleMeterRegistry()));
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
  void fetchWithPageSpecUsesAtomicSessionOperation() {
    var spec =
        SofaScorePageSpecs.eventDetails("https://www.sofascore.com", 123L, "statistics");
    when(session.fetch(spec, "/api/v1/event/123/statistics"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(200, "{\"value\":\"ok\"}"));

    Payload payload =
        client.fetch(session, spec, "/api/v1/event/123/statistics", Payload.class);

    assertThat(payload.value).isEqualTo("ok");
  }

  @Test
  void fetchWithPageSpecRejectsEndpointOutsidePageContract() {
    var spec =
        SofaScorePageSpecs.eventDetails("https://www.sofascore.com", 123L, "statistics");

    assertThatThrownBy(
            () -> client.fetch(session, spec, "/api/v1/event/456/statistics", Payload.class))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("not allowed");
    verify(session, never()).fetch(any(SofaScorePageSpec.class), anyString());
  }

  @Test
  void retriesTransientServerResponsesBeforeDeserializing() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(
            new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"),
            new SofaScoreSession.SofaScoreApiResponse(200, "{\"value\":\"recovered\"}"));

    Payload payload = client.fetch(session, "/api/v1/example", Payload.class);

    assertThat(payload.value).isEqualTo("recovered");
    verify(session, times(2)).fetch("/api/v1/example");
  }

  @Test
  void retriesRateLimitedResponses() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(
            new SofaScoreSession.SofaScoreApiResponse(429, "rate limited"),
            new SofaScoreSession.SofaScoreApiResponse(200, "{\"value\":\"ok\"}"));

    Payload payload = client.fetch(session, "/api/v1/example", Payload.class);

    assertThat(payload.value).isEqualTo("ok");
    verify(session, times(2)).fetch("/api/v1/example");
  }

  @Test
  void doesNotRetryNonTransientClientErrors() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(403, "forbidden"));

    assertThatThrownBy(() -> client.fetch(session, "/api/v1/example", Payload.class))
        .isInstanceOf(SofaScoreFetchException.class)
        .hasMessageContaining("HTTP 403");
    verify(session, times(1)).fetch("/api/v1/example");
  }

  @Test
  void retriesBrowserFailuresWithinConfiguredAttemptLimit() {
    when(session.fetch("/api/v1/example"))
        .thenThrow(new SofaScoreFetchException("temporary browser failure"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(200, "{\"value\":\"ok\"}"));

    Payload payload = client.fetch(session, "/api/v1/example", Payload.class);

    assertThat(payload.value).isEqualTo("ok");
    verify(session, times(2)).fetch("/api/v1/example");
  }

  @Test
  void fetchRejectsNonSuccessfulHttpStatusAfterRetryLimit() {
    when(session.fetch("/api/v1/example"))
        .thenReturn(new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"));

    assertThatThrownBy(() -> client.fetch(session, "/api/v1/example", Payload.class))
        .isInstanceOf(SofaScoreFetchException.class)
        .hasMessageContaining("HTTP 503");
    verify(session, times(3)).fetch("/api/v1/example");
  }

  static class Payload {
    public String value;
  }
}
