package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationBreakdown;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationDailyAggregate;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository.GeneratedContentPerformanceAggregate;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContentGenerationMonitoringServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");
  private ContentGenerationRunRepository runs;
  private PublicationPerformanceSnapshotRepository publicationSnapshots;
  private ContentGenerationMonitoringService service;

  @BeforeEach
  void setUp() {
    runs = mock(ContentGenerationRunRepository.class);
    publicationSnapshots = mock(PublicationPerformanceSnapshotRepository.class);
    service =
        new ContentGenerationMonitoringService(
            runs, publicationSnapshots, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void aggregatesGenerationQualityCostAndPublishedSocialPerformance() {
    GenerationBreakdown success =
        row(
            "SUCCEEDED",
            "provider-a",
            "model-a",
            2,
            200L,
            100L,
            400.0,
            90.0,
            new BigDecimal("0.012000"));
    GenerationBreakdown rejected =
        row(
            "REJECTED",
            "provider-a",
            "model-a",
            1,
            80L,
            0L,
            200.0,
            60.0,
            new BigDecimal("0.002000"));
    when(runs.aggregateGenerationBreakdown(NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(success, rejected));
    GenerationDailyAggregate daily = mock(GenerationDailyAggregate.class);
    when(daily.getActivityDate()).thenReturn(LocalDate.of(2026, 12, 22));
    when(daily.getStatus()).thenReturn("SUCCEEDED");
    when(daily.getRunCount()).thenReturn(2L);
    when(runs.aggregateDailyGeneration(NOW.minusSeconds(86400), NOW)).thenReturn(List.of(daily));
    GeneratedContentPerformanceAggregate channel = mock(GeneratedContentPerformanceAggregate.class);
    when(channel.getChannelId()).thenReturn("telegram-main");
    when(channel.getPublicationCount()).thenReturn(3L);
    when(channel.getViews()).thenReturn(10000L);
    when(channel.getReactions()).thenReturn(300L);
    when(channel.getForwards()).thenReturn(100L);
    when(channel.getComments()).thenReturn(50L);
    when(publicationSnapshots.aggregateGeneratedContentPerformance(NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(channel));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.summary().totalRuns()).isEqualTo(3);
    assertThat(report.summary().succeeded()).isEqualTo(2);
    assertThat(report.summary().rejected()).isEqualTo(1);
    assertThat(report.summary().successRatePercent()).isEqualTo(66.67);
    assertThat(report.summary().promptTokens()).isEqualTo(280);
    assertThat(report.summary().completionTokens()).isEqualTo(100);
    assertThat(report.summary().averageLatencyMillis()).isEqualTo(333.3);
    assertThat(report.summary().averageQualityScore()).isEqualTo(80.0);
    assertThat(report.summary().estimatedCostUsd()).isEqualByComparingTo("0.014000");
    assertThat(report.publishedPerformance().views()).isEqualTo(10000);
    assertThat(report.publishedPerformance().interactions()).isEqualTo(450);
    assertThat(report.publishedPerformance().engagementRatePercent()).isEqualTo(4.5);
    assertThat(report.daily()).hasSize(1);
    assertThat(report.providerModels()).hasSize(1);
    assertThat(report.insights())
        .extracting(ContentGenerationMonitoringService.OperationalInsight::code)
        .contains("LOW_SUCCESS_RATE");
    assertThat(report.insights())
        .extracting(ContentGenerationMonitoringService.OperationalInsight::severity)
        .contains("CRITICAL");
  }

  @Test
  void hidesPartialCostTotalsAndReportsCoverage() {
    GenerationBreakdown partial =
        row(
            "SUCCEEDED",
            "provider-a",
            "model-a",
            3,
            30L,
            15L,
            100.0,
            80.0,
            new BigDecimal("0.006000"));
    when(partial.getCostSampleCount()).thenReturn(2L);
    when(runs.aggregateGenerationBreakdown(NOW.minusSeconds(3600), NOW))
        .thenReturn(List.of(partial));
    when(runs.aggregateDailyGeneration(NOW.minusSeconds(3600), NOW)).thenReturn(List.of());
    when(publicationSnapshots.aggregateGeneratedContentPerformance(NOW.minusSeconds(3600), NOW))
        .thenReturn(List.of());

    var report = service.report(NOW.minusSeconds(3600), NOW);

    assertThat(report.summary().estimatedCostUsd()).isNull();
    assertThat(report.summary().costCoverageRuns()).isEqualTo(2);
    assertThat(report.summary().costCoveragePercent()).isEqualTo(66.67);
    assertThat(report.providerModels().get(0).estimatedCostUsd()).isNull();
    assertThat(report.providerModels().get(0).costCoveragePercent()).isEqualTo(66.67);
    assertThat(report.insights())
        .extracting(ContentGenerationMonitoringService.OperationalInsight::code)
        .contains("INCOMPLETE_COST_TELEMETRY");
  }

  @Test
  void defaultsToThirtyDaysAndRejectsInvalidOrOversizedRanges() {
    when(runs.aggregateGenerationBreakdown(NOW.minusSeconds(30L * 86400), NOW))
        .thenReturn(List.of());
    when(runs.aggregateDailyGeneration(NOW.minusSeconds(30L * 86400), NOW)).thenReturn(List.of());
    when(publicationSnapshots.aggregateGeneratedContentPerformance(
            NOW.minusSeconds(30L * 86400), NOW))
        .thenReturn(List.of());

    var emptyReport = service.report(null, null);
    assertThat(emptyReport.summary().totalRuns()).isZero();
    assertThat(emptyReport.insights())
        .singleElement()
        .extracting(ContentGenerationMonitoringService.OperationalInsight::code)
        .isEqualTo("NO_GENERATION_DATA");
    assertThatThrownBy(() -> service.report(NOW, NOW)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(94L * 86400), NOW))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("93 days");
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(3600), NOW.plusSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private GenerationBreakdown row(
      String status,
      String provider,
      String model,
      long count,
      Long prompt,
      Long completion,
      Double latency,
      Double quality,
      BigDecimal cost) {
    GenerationBreakdown row = mock(GenerationBreakdown.class);
    when(row.getStatus()).thenReturn(status);
    when(row.getProvider()).thenReturn(provider);
    when(row.getModel()).thenReturn(model);
    when(row.getRunCount()).thenReturn(count);
    when(row.getPromptTokens()).thenReturn(prompt);
    when(row.getCompletionTokens()).thenReturn(completion);
    when(row.getAverageLatencyMillis()).thenReturn(latency);
    when(row.getAverageQualityScore()).thenReturn(quality);
    when(row.getQualitySampleCount()).thenReturn(quality == null ? 0L : count);
    when(row.getEstimatedCostUsd()).thenReturn(cost);
    when(row.getCostSampleCount()).thenReturn(cost == null ? 0L : count);
    return row;
  }
}
