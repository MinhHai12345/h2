package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreProviderResilienceTest {
  private SofaScoreProperties properties;
  private SimpleMeterRegistry registry;
  private SofaScoreProviderResilience resilience;

  @BeforeEach
  void setUp() {
    properties = new SofaScoreProperties();
    properties.setCircuitBreakerFailureThreshold(2);
    properties.setCircuitBreakerOpenDurationMillis(60_000);
    registry = new SimpleMeterRegistry();
    resilience = new SofaScoreProviderResilience(properties, registry);
  }

  @Test
  void opensCircuitAfterConfiguredConsecutiveTransportFailures() {
    for (int i = 0; i < 2; i++) {
      assertThat(
              resilience
                  .execute(() -> new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"))
                  .status())
          .isEqualTo(503);
    }

    assertThat(registry.get("h2.sofascore.circuit.state").gauge().value()).isEqualTo(1.0);
    assertThatThrownBy(
            () ->
                resilience.execute(
                    () -> new SofaScoreSession.SofaScoreApiResponse(200, "{}")))
        .isInstanceOf(SofaScoreCircuitOpenException.class);
  }

  @Test
  void closesCircuitAfterSuccessfulHalfOpenProbe() {
    properties.setCircuitBreakerOpenDurationMillis(0);
    for (int i = 0; i < 2; i++) {
      assertThat(
              resilience
                  .execute(() -> new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"))
                  .status())
          .isEqualTo(503);
    }

    SofaScoreSession.SofaScoreApiResponse response =
        resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(200, "{}"));

    assertThat(response.status()).isEqualTo(200);
    assertThat(registry.get("h2.sofascore.circuit.state").gauge().value()).isEqualTo(0.0);
  }

  @Test
  void allowsClientErrorsWithoutOpeningCircuit() {
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(403, "forbidden"));
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(403, "forbidden"));

    assertThat(registry.get("h2.sofascore.circuit.state").gauge().value()).isEqualTo(0.0);
    assertThat(registry.get("h2.sofascore.requests").tag("outcome", "client_error").counter().count())
        .isEqualTo(2.0);
  }

  @Test
  void reachableClientResponseResetsConsecutiveFailureCount() {
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"));
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(403, "forbidden"));
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"));

    assertThat(registry.get("h2.sofascore.circuit.state").gauge().value()).isEqualTo(0.0);
  }

  @Test
  void reachableClientResponseCompletesHalfOpenProbe() {
    properties.setCircuitBreakerOpenDurationMillis(0);
    for (int i = 0; i < 2; i++) {
      assertThat(
              resilience
                  .execute(() -> new SofaScoreSession.SofaScoreApiResponse(503, "unavailable"))
                  .status())
          .isEqualTo(503);
    }

    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(404, "not found"));

    assertThat(registry.get("h2.sofascore.circuit.state").gauge().value()).isEqualTo(0.0);
  }

  @Test
  void recordsRetryCounter() {
    resilience.recordRetry();
    resilience.recordRetry();

    assertThat(registry.get("h2.sofascore.retries").counter().count()).isEqualTo(2.0);
  }

  @Test
  void recordsRequestDuration() {
    resilience.execute(() -> new SofaScoreSession.SofaScoreApiResponse(200, "{}"));

    assertThat(registry.get("h2.sofascore.request.duration").timer().count()).isEqualTo(1);
  }
}
