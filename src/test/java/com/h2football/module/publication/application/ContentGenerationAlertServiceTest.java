package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.ContentGenerationAlertStatus;
import com.h2football.module.publication.domain.repository.ContentGenerationAlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContentGenerationAlertServiceTest {
  private final ContentGenerationAlertRepository repository =
      mock(ContentGenerationAlertRepository.class);
  private final ContentGenerationMonitoringService monitoring =
      mock(ContentGenerationMonitoringService.class);
  private final Clock clock = Clock.fixed(Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
  private final ContentGenerationAlertService service =
      new ContentGenerationAlertService(repository, monitoring, clock);

  @Test
  void persistsOperationalInsightsThroughAtomicDeduplication() {
    var insight =
        new ContentGenerationMonitoringService.OperationalInsight(
            "LOW_SUCCESS_RATE",
            "WARNING",
            "Generation success rate is low",
            "Review provider errors and generation quality.");
    when(monitoring.report(null, null))
        .thenReturn(
            report(
                List.of(
                    insight,
                    new ContentGenerationMonitoringService.OperationalInsight(
                        "GENERATION_HEALTHY", "INFO", "Healthy", "Keep monitoring."))));
    when(repository.findAllByOrderByLastDetectedAtDesc(
            org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class)))
        .thenReturn(List.of());

    var result = service.evaluate(null, null);

    assertThat(result.detectedCount()).isEqualTo(1);
    verify(repository)
        .recordDetection(
            "LOW_SUCCESS_RATE",
            "WARNING",
            "Generation success rate is low",
            "Review provider errors and generation quality.",
            clock.instant());
  }

  @Test
  void doesNotCreatePersistentAlertsForHealthyOrEmptyDataInsights() {
    when(monitoring.report(null, null))
        .thenReturn(
            report(
                List.of(
                    new ContentGenerationMonitoringService.OperationalInsight(
                        "GENERATION_HEALTHY", "INFO", "Healthy", "Keep monitoring."),
                    new ContentGenerationMonitoringService.OperationalInsight(
                        "NO_GENERATION_DATA", "INFO", "No data", "Collect data."))));
    when(repository.findAllByOrderByLastDetectedAtDesc(
            org.mockito.ArgumentMatchers.any(org.springframework.data.domain.Pageable.class)))
        .thenReturn(List.of());

    var result = service.evaluate(null, null);

    assertThat(result.detectedCount()).isZero();
    verify(repository, never())
        .recordDetection(
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.anyString(),
            org.mockito.ArgumentMatchers.any());
  }

  @Test
  void validatesPaginationBounds() {
    assertThatThrownBy(() -> service.list(null, -1, 10))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.list(ContentGenerationAlertStatus.OPEN, 0, 101))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private ContentGenerationMonitoringService.MonitoringReport report(
      List<ContentGenerationMonitoringService.OperationalInsight> insights) {
    return new ContentGenerationMonitoringService.MonitoringReport(
        Instant.parse("2026-12-01T00:00:00Z"),
        clock.instant(),
        null,
        List.of(),
        List.of(),
        null,
        insights);
  }
}
