package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.ContentGenerationAlert;
import com.h2football.module.publication.domain.repository.ContentGenerationAlertRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ContentGenerationAlertServiceTest {
  private final ContentGenerationAlertRepository repository =
      mock(ContentGenerationAlertRepository.class);
  private final ContentGenerationMonitoringService monitoring =
      mock(ContentGenerationMonitoringService.class);
  private final Clock clock = Clock.fixed(
      Instant.parse("2026-12-22T10:00:00Z"), ZoneOffset.UTC);
  private final ContentGenerationAlertService service =
      new ContentGenerationAlertService(repository, monitoring, clock);

  @Test
  void persistsOperationalInsightsAsDeduplicatedAlerts() {
    var insight = new ContentGenerationMonitoringService.OperationalInsight(
        "LOW_SUCCESS_RATE", "WARNING", "Generation success rate is low",
        "Review provider errors and generation quality.");
    when(monitoring.report(null, null)).thenReturn(report(List.of(
        insight, new ContentGenerationMonitoringService.OperationalInsight(
            "GENERATION_HEALTHY", "INFO", "Healthy", "Keep monitoring."))));
    when(repository.findByAlertCode("LOW_SUCCESS_RATE")).thenReturn(Optional.empty());
    when(repository.save(any(ContentGenerationAlert.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    when(repository.findAllByOrderByLastDetectedAtDesc()).thenReturn(List.of());

    var result = service.evaluate(null, null);

    assertThat(result.detectedCount()).isEqualTo(1);
    verify(repository).save(any(ContentGenerationAlert.class));
  }

  @Test
  void doesNotCreatePersistentAlertsForHealthyOrEmptyDataInsights() {
    when(monitoring.report(null, null)).thenReturn(report(List.of(
        new ContentGenerationMonitoringService.OperationalInsight(
            "GENERATION_HEALTHY", "INFO", "Healthy", "Keep monitoring."),
        new ContentGenerationMonitoringService.OperationalInsight(
            "NO_GENERATION_DATA", "INFO", "No data", "Collect data."))));
    when(repository.findAllByOrderByLastDetectedAtDesc()).thenReturn(List.of());

    var result = service.evaluate(null, null);

    assertThat(result.detectedCount()).isZero();
    verify(repository, org.mockito.Mockito.never()).save(any());
  }

  private ContentGenerationMonitoringService.MonitoringReport report(
      List<ContentGenerationMonitoringService.OperationalInsight> insights) {
    return new ContentGenerationMonitoringService.MonitoringReport(
        Instant.parse("2026-12-01T00:00:00Z"), clock.instant(), null,
        List.of(), List.of(), null, insights);
  }
}
