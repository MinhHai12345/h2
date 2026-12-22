package com.h2football.module.analytics.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ModelMonitoringAlertTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

  @Test
  void acknowledgesAndResolvesAlert() {
    ModelMonitoringAlert alert =
        new ModelMonitoringAlert(
            12L,
            Provider.SOFASCORE,
            "model-v3",
            "BRIER_SCORE",
            new BigDecimal("0.1"),
            new BigDecimal("0.2"),
            new BigDecimal("100"),
            NOW);

    alert.acknowledge("operator", NOW.plusSeconds(60));
    assertThat(alert.getStatus()).isEqualTo(ModelMonitoringAlertStatus.ACKNOWLEDGED);
    assertThat(alert.getAcknowledgedBy()).isEqualTo("operator");

    alert.resolve("operator", NOW.plusSeconds(120));
    assertThat(alert.getStatus()).isEqualTo(ModelMonitoringAlertStatus.RESOLVED);
    assertThat(alert.getResolvedAt()).isEqualTo(NOW.plusSeconds(120));
  }

  @Test
  void rejectsAcknowledgementAfterAlertWasAcknowledged() {
    ModelMonitoringAlert alert =
        new ModelMonitoringAlert(
            12L,
            Provider.SOFASCORE,
            "model-v3",
            "BRIER_SCORE",
            BigDecimal.ONE,
            new BigDecimal("2"),
            new BigDecimal("100"),
            NOW);
    alert.acknowledge("operator", NOW.plusSeconds(1));

    assertThatThrownBy(() -> alert.acknowledge("operator", NOW.plusSeconds(2)))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void reopensResolvedAlertWhenDegradationIsDetectedAgain() {
    ModelMonitoringAlert alert =
        new ModelMonitoringAlert(
            12L,
            Provider.SOFASCORE,
            "model-v3",
            "BRIER_SCORE",
            new BigDecimal("0.1"),
            new BigDecimal("0.2"),
            new BigDecimal("100"),
            NOW);
    alert.acknowledge("operator", NOW.plusSeconds(1));
    alert.resolve("operator", NOW.plusSeconds(2));

    alert.recordDetection(
        new BigDecimal("0.1"), new BigDecimal("0.3"), new BigDecimal("200"), NOW.plusSeconds(3));

    assertThat(alert.getStatus()).isEqualTo(ModelMonitoringAlertStatus.OPEN);
    assertThat(alert.getAcknowledgedAt()).isNull();
    assertThat(alert.getResolvedAt()).isNull();
    assertThat(alert.getLatestIncreasePercent()).isEqualByComparingTo("200");
    assertThat(alert.getFirstDetectedAt()).isEqualTo(NOW);
    assertThat(alert.getLastDetectedAt()).isEqualTo(NOW.plusSeconds(3));
  }
}
