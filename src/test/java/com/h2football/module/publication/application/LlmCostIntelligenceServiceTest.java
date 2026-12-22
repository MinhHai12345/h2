package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationBreakdown;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class LlmCostIntelligenceServiceTest {
  private final ContentGenerationRunRepository runs = mock(ContentGenerationRunRepository.class);
  private final ContentGenerationMonitoringService monitoring =
      mock(ContentGenerationMonitoringService.class);

  @Test
  void exposesCostAndIndependentPromptAndCompletionTokenCoverage() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-11T00:00:00Z");
    when(monitoring.report(from, to)).thenReturn(report(from, to));
    GenerationBreakdown row =
        row("provider-a", "model-a", 10, 10, 1000L, 500L, new BigDecimal("0.250000"), 10, 10);
    when(runs.aggregateGenerationBreakdown(from, to)).thenReturn(List.of(row));

    var result =
        new LlmCostIntelligenceService(runs, monitoring, new BigDecimal("10")).report(from, to);

    assertThat(result.costDataComplete()).isTrue();
    assertThat(result.completeCostUsd()).isEqualByComparingTo("0.250000");
    assertThat(result.costPerThousandTokensUsd()).isEqualByComparingTo("0.166667");
    assertThat(result.projectedMonthlyCostUsd()).isEqualByComparingTo("0.750000");
    assertThat(result.promptTokenCoveragePercent()).isEqualTo(100.0);
    assertThat(result.completionTokenCoveragePercent()).isEqualTo(100.0);
    assertThat(result.providers())
        .singleElement()
        .satisfies(
            provider -> {
              assertThat(provider.costDataComplete()).isTrue();
              assertThat(provider.completeCostUsd()).isEqualByComparingTo("0.250000");
              assertThat(provider.promptTokenCoveragePercent()).isEqualTo(100.0);
            });
  }

  @Test
  void suppressesCompleteTotalsAndForecastWhenCostTelemetryIsPartial() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-11T00:00:00Z");
    when(monitoring.report(from, to)).thenReturn(report(from, to));
    GenerationBreakdown partialCoverage =
        row("provider-a", "model-a", 10, 7, 1000L, 500L, new BigDecimal("0.175000"), 7, 8);
    when(runs.aggregateGenerationBreakdown(from, to)).thenReturn(List.of(partialCoverage));

    var result = new LlmCostIntelligenceService(runs, monitoring, BigDecimal.ZERO).report(from, to);

    assertThat(result.observedCostUsd()).isEqualByComparingTo("0.175000");
    assertThat(result.completeCostUsd()).isNull();
    assertThat(result.projectedMonthlyCostUsd()).isNull();
    assertThat(result.costCoveragePercent()).isEqualTo(70.0);
    assertThat(result.promptTokenCoveragePercent()).isEqualTo(70.0);
    assertThat(result.completionTokenCoveragePercent()).isEqualTo(80.0);
    assertThat(result.insights())
        .extracting(LlmCostIntelligenceService.CostInsight::code)
        .contains("COST_TELEMETRY_INCOMPLETE", "TOKEN_TELEMETRY_INCOMPLETE");
  }

  @Test
  void suppressesCostPerThousandTokensWhenTokenCoverageIsIncomplete() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-11T00:00:00Z");
    when(monitoring.report(from, to)).thenReturn(report(from, to));
    GenerationBreakdown incompleteTokenCoverage =
        row("provider-a", "model-a", 10, 10, 1000L, 500L, new BigDecimal("0.250000"), 7, 8);
    when(runs.aggregateGenerationBreakdown(from, to)).thenReturn(List.of(incompleteTokenCoverage));

    var result = new LlmCostIntelligenceService(runs, monitoring, BigDecimal.ZERO).report(from, to);

    assertThat(result.costDataComplete()).isTrue();
    assertThat(result.completeCostUsd()).isEqualByComparingTo("0.250000");
    assertThat(result.costPerThousandTokensUsd()).isNull();
    assertThat(result.promptTokenCoveragePercent()).isEqualTo(70.0);
    assertThat(result.completionTokenCoveragePercent()).isEqualTo(80.0);
    assertThat(result.insights())
        .extracting(LlmCostIntelligenceService.CostInsight::code)
        .contains("TOKEN_TELEMETRY_INCOMPLETE");
  }

  private ContentGenerationMonitoringService.MonitoringReport report(Instant from, Instant to) {
    return new ContentGenerationMonitoringService.MonitoringReport(
        from, to, null, List.of(), List.of(), null, List.of());
  }

  private GenerationBreakdown row(
      String provider,
      String model,
      long count,
      long covered,
      Long prompt,
      Long completion,
      BigDecimal cost,
      long promptCoverage,
      long completionCoverage) {
    GenerationBreakdown row = mock(GenerationBreakdown.class);
    when(row.getProvider()).thenReturn(provider);
    when(row.getModel()).thenReturn(model);
    when(row.getRunCount()).thenReturn(count);
    when(row.getCostSampleCount()).thenReturn(covered);
    when(row.getPromptTokens()).thenReturn(prompt);
    when(row.getCompletionTokens()).thenReturn(completion);
    when(row.getPromptTokenSampleCount()).thenReturn(promptCoverage);
    when(row.getCompletionTokenSampleCount()).thenReturn(completionCoverage);
    when(row.getEstimatedCostUsd()).thenReturn(cost);
    return row;
  }
}
