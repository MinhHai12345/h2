package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditorialExperimentStatisticalEvaluationServiceTest {
  private EditorialExperimentPerformanceService performance;
  private EditorialExperimentStatisticalEvaluationService service;

  @BeforeEach
  void setUp() {
    performance = mock(EditorialExperimentPerformanceService.class);
    service = new EditorialExperimentStatisticalEvaluationService(performance);
  }

  @Test
  void returnsIntervalsAndPairwiseDifferenceForQualifiedVariants() {
    when(performance.report(9L))
        .thenReturn(
            report(
                true, List.of(variant("A", 100, 1000, 0, true), variant("B", 80, 1000, 0, true))));

    var result = service.evaluate(9L);

    assertThat(result.variantIntervals()).hasSize(2);
    assertThat(result.variantIntervals().get(0).interactionsPerThousandViews()).isEqualTo(100.0);
    assertThat(result.variantIntervals().get(0).confidence95Lower()).isNotNull();
    assertThat(result.pairwiseDifferences()).hasSize(1);
    assertThat(result.pairwiseDifferences().get(0).rateDifferencePerThousandViews())
        .isEqualTo(20.0);
  }

  @Test
  void withholdsIntervalsAndPairwiseResultsWhenSampleIsNotQualified() {
    when(performance.report(9L))
        .thenReturn(
            report(
                false,
                List.of(variant("A", 10, 1000, 5, false), variant("B", 10, 1000, 5, false))));

    var result = service.evaluate(9L);

    assertThat(result.variantIntervals())
        .allSatisfy(
            interval -> {
              assertThat(interval.intervalAvailable()).isFalse();
              assertThat(interval.confidence95Lower()).isNull();
              assertThat(interval.confidence95Upper()).isNull();
            });
    assertThat(result.pairwiseDifferences()).isEmpty();
  }

  @Test
  void withholdsIntervalWhenThereAreNoViews() {
    when(performance.report(9L))
        .thenReturn(
            report(true, List.of(variant("A", 0, 0, 0, true), variant("B", 10, 1000, 10, true))));

    var result = service.evaluate(9L);

    assertThat(result.variantIntervals().get(0).intervalAvailable()).isFalse();
    assertThat(result.pairwiseDifferences()).isEmpty();
  }

  private static EditorialExperimentPerformanceService.VariantPerformance variant(
      String key, long reactions, long views, long forwards, boolean qualified) {
    return new EditorialExperimentPerformanceService.VariantPerformance(
        key,
        10,
        10,
        10,
        views,
        reactions,
        forwards,
        0,
        views == 0 ? 0 : (reactions + forwards) * 100.0 / views,
        2,
        qualified);
  }

  private static EditorialExperimentPerformanceService.ExperimentPerformanceReport report(
      boolean eligible, List<EditorialExperimentPerformanceService.VariantPerformance> variants) {
    return new EditorialExperimentPerformanceService.ExperimentPerformanceReport(
        9L,
        "Editorial test",
        "telegram-main",
        EditorialExperimentStatus.COMPLETED,
        Instant.parse("2026-12-01T00:00:00Z"),
        Instant.parse("2026-12-08T00:00:00Z"),
        2,
        24,
        72,
        variants,
        eligible,
        "observational");
  }
}
