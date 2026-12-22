package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.analytics.domain.model.ModelMonitoringStatus;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.ModelMonitoringRunRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AnalyticsOperationsDashboardApplicationServiceTest {
  @Mock private ModelRegistryApplicationService registry;
  @Mock private ModelMonitoringRunRepository monitoringRuns;
  @Mock private ModelMonitoringAlertRepository monitoringAlerts;
  @Mock private ModelEvaluationApplicationService evaluation;

  @InjectMocks private AnalyticsOperationsDashboardApplicationService dashboard;

  @Test
  void aggregatesChampionMonitoringAlertsAndEvaluationCoverage() {
    Instant now = Instant.parse("2026-12-07T10:00:00Z");
    ModelRegistryEntry champion =
        new ModelRegistryEntry(Provider.SOFASCORE, "model-v3", "Current champion");
    champion.promote(now);
    when(registry.findByProvider(Provider.SOFASCORE)).thenReturn(List.of(champion));

    ModelMonitoringRun run =
        new ModelMonitoringRun(
            10L,
            Provider.SOFASCORE,
            "model-v3",
            ModelMonitoringStatus.HEALTHY,
            20,
            new BigDecimal("25"),
            40,
            null,
            null,
            null,
            null,
            null,
            null,
            now);
    when(monitoringRuns.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(
            10L, Provider.SOFASCORE))
        .thenReturn(List.of(run));

    ModelMonitoringAlert openAlert =
        new ModelMonitoringAlert(
            10L,
            Provider.SOFASCORE,
            "model-v3",
            "BRIER_SCORE",
            BigDecimal.ONE,
            new BigDecimal("2"),
            new BigDecimal("100"),
            now);
    ModelMonitoringAlert resolvedAlert =
        new ModelMonitoringAlert(
            10L,
            Provider.SOFASCORE,
            "model-v3",
            "EXPECTED_GOALS_MAE",
            BigDecimal.ONE,
            new BigDecimal("2"),
            new BigDecimal("100"),
            now);
    resolvedAlert.resolve("operator", now.plusSeconds(1));
    when(monitoringAlerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(
            10L, Provider.SOFASCORE))
        .thenReturn(List.of(openAlert, resolvedAlert));

    when(evaluation.findSeasonEvaluation(10L, Provider.SOFASCORE))
        .thenReturn(
            List.of(
                new ModelEvaluationApplicationService.ModelEvaluationReport(
                    10L,
                    Provider.SOFASCORE,
                    "model-v3",
                    10,
                    7,
                    3,
                    0,
                    new BigDecimal("0.2"),
                    new BigDecimal("0.4"),
                    6,
                    new BigDecimal("0.8"),
                    new BigDecimal("0.5"),
                    List.of())));

    var result = dashboard.getDashboard(10L, Provider.SOFASCORE);

    assertThat(result.champion().modelVersion()).isEqualTo("model-v3");
    assertThat(result.latestMonitoring().status()).isEqualTo(ModelMonitoringStatus.HEALTHY);
    assertThat(result.alerts().open()).isEqualTo(1);
    assertThat(result.alerts().resolved()).isEqualTo(1);
    assertThat(result.alerts().total()).isEqualTo(2);
    assertThat(result.evaluationCoverage().predictionSnapshots()).isEqualTo(10);
    assertThat(result.evaluationCoverage().evaluatedSnapshots()).isEqualTo(7);
    assertThat(result.evaluationCoverage().pendingSnapshots()).isEqualTo(3);
    assertThat(result.evaluationCoverage().goalMetricSnapshots()).isEqualTo(6);
    assertThat(result.evaluationCoverage().evaluationRatePercent()).isEqualByComparingTo("70.00");
    assertThat(result.modelPerformance()).hasSize(1);
    assertThat(result.modelPerformance().get(0).averageBrierScore()).isEqualByComparingTo("0.2");
  }

  @Test
  void returnsEmptyOperationalStateWhenNoChampionOrHistoryExists() {
    when(registry.findByProvider(Provider.SOFASCORE)).thenReturn(List.of());
    when(monitoringRuns.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(
            10L, Provider.SOFASCORE))
        .thenReturn(List.of());
    when(monitoringAlerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(
            10L, Provider.SOFASCORE))
        .thenReturn(List.of());
    when(evaluation.findSeasonEvaluation(10L, Provider.SOFASCORE)).thenReturn(List.of());

    var result = dashboard.getDashboard(10L, Provider.SOFASCORE);

    assertThat(result.champion()).isNull();
    assertThat(result.latestMonitoring()).isNull();
    assertThat(result.alerts().total()).isZero();
    assertThat(result.evaluationCoverage().evaluationRatePercent()).isEqualByComparingTo("0.00");
    assertThat(result.modelPerformance()).isEmpty();
  }
}
