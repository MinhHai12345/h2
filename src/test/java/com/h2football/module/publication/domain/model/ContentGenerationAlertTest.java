package com.h2football.module.publication.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class ContentGenerationAlertTest {
  @Test
  void tracksAcknowledgementResolutionAndReopensOnNewDetection() {
    Instant first = Instant.parse("2026-12-20T10:00:00Z");
    Instant acknowledged = first.plusSeconds(60);
    Instant resolved = acknowledged.plusSeconds(60);
    Instant detectedAgain = resolved.plusSeconds(60);
    ContentGenerationAlert alert =
        new ContentGenerationAlert(
            "LOW_SUCCESS_RATE",
            "warning",
            "Success rate is low",
            "Review provider failures",
            first);

    alert.acknowledge("operator-a", acknowledged);
    assertThat(alert.getStatus()).isEqualTo(ContentGenerationAlertStatus.ACKNOWLEDGED);
    assertThat(alert.getAcknowledgedBy()).isEqualTo("operator-a");

    alert.resolve("operator-a", resolved);
    assertThat(alert.getStatus()).isEqualTo(ContentGenerationAlertStatus.RESOLVED);
    assertThat(alert.getResolvedAt()).isEqualTo(resolved);

    alert.recordDetection(
        "critical", "Success rate remains low", "Inspect provider availability", detectedAgain);
    assertThat(alert.getStatus()).isEqualTo(ContentGenerationAlertStatus.OPEN);
    assertThat(alert.getFirstDetectedAt()).isEqualTo(detectedAgain);
    assertThat(alert.getLastDetectedAt()).isEqualTo(detectedAgain);
    assertThat(alert.getOccurrenceCount()).isEqualTo(1);
    assertThat(alert.getAcknowledgedAt()).isNull();
    assertThat(alert.getResolvedAt()).isNull();
    assertThat(alert.getSeverity()).isEqualTo("CRITICAL");
  }

  @Test
  void rejectsInvalidOperatorAndRepeatedResolution() {
    Instant detected = Instant.parse("2026-12-20T10:00:00Z");
    ContentGenerationAlert alert =
        new ContentGenerationAlert(
            "LOW_SUCCESS_RATE",
            "warning",
            "Success rate is low",
            "Review provider failures",
            detected);

    assertThatThrownBy(() -> alert.acknowledge(" ", detected))
        .isInstanceOf(IllegalArgumentException.class);
    alert.resolve("operator-a", detected);
    assertThatThrownBy(() -> alert.resolve("operator-a", detected.plusSeconds(1)))
        .isInstanceOf(IllegalStateException.class);
  }
}
