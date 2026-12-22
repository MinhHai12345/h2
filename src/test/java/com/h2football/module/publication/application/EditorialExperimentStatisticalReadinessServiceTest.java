package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.application.EditorialExperimentIntegrityService.ExperimentIntegrityReport;
import com.h2football.module.publication.application.EditorialExperimentIntegrityService.VariantIntegrity;
import com.h2football.module.publication.application.EditorialExperimentStatisticalEvaluationService.PairwiseDifference;
import com.h2football.module.publication.application.EditorialExperimentStatisticalEvaluationService.StatisticalEvaluation;
import com.h2football.module.publication.application.EditorialExperimentStatisticalEvaluationService.VariantInterval;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditorialExperimentStatisticalReadinessServiceTest {
  private EditorialExperimentIntegrityService integrity;
  private EditorialExperimentStatisticalEvaluationService evaluation;
  private EditorialExperimentStatisticalReadinessService service;

  @BeforeEach
  void setUp() {
    integrity = mock(EditorialExperimentIntegrityService.class);
    evaluation = mock(EditorialExperimentStatisticalEvaluationService.class);
    service = new EditorialExperimentStatisticalReadinessService(integrity, evaluation);
  }

  @Test
  void allowsEvaluationWithWarningsWhenAuditMetadataIsIncomplete() {
    when(integrity.report(4L)).thenReturn(integrityReport(8, 6, 2, 0, 1, true));
    when(evaluation.evaluate(4L)).thenReturn(evaluation(true, true));

    var result = service.assess(4L);

    assertThat(result.status())
        .isEqualTo(
            EditorialExperimentStatisticalReadinessService.ReadinessStatus.READY_WITH_WARNINGS);
    assertThat(result.statisticalEvaluationAllowed()).isTrue();
    assertThat(result.blockers()).isEmpty();
    assertThat(result.warnings()).anyMatch(value -> value.contains("thiếu metadata kiểm toán"));
  }

  @Test
  void blocksWhenAnyVariantHasInsufficientObservedSample() {
    when(integrity.report(4L)).thenReturn(integrityReport(8, 8, 0, 0, 2, false));
    when(evaluation.evaluate(4L)).thenReturn(evaluation(false, false));

    var result = service.assess(4L);

    assertThat(result.status())
        .isEqualTo(EditorialExperimentStatisticalReadinessService.ReadinessStatus.BLOCKED);
    assertThat(result.statisticalEvaluationAllowed()).isFalse();
    assertThat(result.blockers()).anyMatch(value -> value.contains("minimum sample size"));
  }

  @Test
  void blocksWhenConfidenceIntervalCannotBeCalculatedForEveryVariant() {
    when(integrity.report(4L)).thenReturn(integrityReport(8, 8, 0, 0, 0, true));
    when(evaluation.evaluate(4L)).thenReturn(evaluation(true, false));

    var result = service.assess(4L);

    assertThat(result.status())
        .isEqualTo(EditorialExperimentStatisticalReadinessService.ReadinessStatus.BLOCKED);
    assertThat(result.blockers()).anyMatch(value -> value.contains("khoảng tin cậy"));
  }

  @Test
  void returnsReadyWhenAllGatesPassWithoutWarnings() {
    when(integrity.report(4L)).thenReturn(integrityReport(8, 8, 0, 0, 0, true));
    when(evaluation.evaluate(4L)).thenReturn(evaluation(true, true));

    var result = service.assess(4L);

    assertThat(result.status())
        .isEqualTo(EditorialExperimentStatisticalReadinessService.ReadinessStatus.READY);
    assertThat(result.statisticalEvaluationAllowed()).isTrue();
    assertThat(result.blockers()).isEmpty();
    assertThat(result.warnings()).isEmpty();
  }

  private ExperimentIntegrityReport integrityReport(
      long assigned,
      long audited,
      long missingAudit,
      long unknown,
      long imbalance,
      boolean sampleQualified) {
    List<VariantIntegrity> variants =
        List.of(
            new VariantIntegrity(
                "A", "A", assigned / 2, 50, 4, sampleQualified ? 4 : 1, 0, 0, sampleQualified),
            new VariantIntegrity(
                "B", "B", assigned / 2, 50, 4, sampleQualified ? 4 : 1, 0, 0, sampleQualified));
    return new ExperimentIntegrityReport(
        4L,
        "Editorial experiment",
        "telegram-main",
        com.h2football.module.publication.domain.model.EditorialExperimentStatus.COMPLETED,
        4,
        assigned,
        audited,
        missingAudit,
        0,
        100,
        imbalance,
        unknown,
        imbalance == 0 && unknown == 0,
        sampleQualified,
        variants,
        List.of(),
        "note");
  }

  private StatisticalEvaluation evaluation(boolean eligible, boolean intervalsAvailable) {
    List<VariantInterval> intervals =
        List.of(
            new VariantInterval("A", 4, 1000, 20, 10.0, 30.0, intervalsAvailable),
            new VariantInterval("B", 4, 1000, 18, 9.0, 27.0, intervalsAvailable));
    return new StatisticalEvaluation(
        4L, "Editorial experiment", eligible, intervals, List.<PairwiseDifference>of(), "note");
  }
}
