package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.DataQualityIssue;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.DataQualityStatus;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.SeasonAnalyticsDataQualityReport;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlertStatus;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonDataQualityOperationsDashboardApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
  private SeasonAnalyticsDataQualityApplicationService dataQuality;
  private SeasonDataQualityExecutionRepository executions;
  private ModelMonitoringAlertRepository alerts;
  private SeasonDataQualityOperationsDashboardApplicationService service;

  @BeforeEach
  void setUp() {
    dataQuality = mock(SeasonAnalyticsDataQualityApplicationService.class);
    executions = mock(SeasonDataQualityExecutionRepository.class);
    alerts = mock(ModelMonitoringAlertRepository.class);
    service =
        new SeasonDataQualityOperationsDashboardApplicationService(
            dataQuality, executions, alerts, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void aggregatesQualityExecutionAndAlertSignalsWithoutMutatingData() {
    when(dataQuality.assess(12L, Provider.SOFASCORE)).thenReturn(qualityReport());
    when(executions.findTop100BySeasonIdOrderByCreatedAtDesc(12L))
        .thenReturn(
            List.of(
                execution(SeasonDataQualityExecutionStatus.COMPLETED, NOW.minusSeconds(60), NOW),
                execution(
                    SeasonDataQualityExecutionStatus.PARTIAL_FAILURE,
                    NOW.minusSeconds(120),
                    NOW.minusSeconds(90)),
                execution(
                    SeasonDataQualityExecutionStatus.FAILED,
                    NOW.minusSeconds(180),
                    NOW.minusSeconds(170))));
    List<ModelMonitoringAlert> alertRows =
        List.of(
            alert(ModelMonitoringAlertStatus.OPEN), alert(ModelMonitoringAlertStatus.ACKNOWLEDGED));
    when(alerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(12L, Provider.SOFASCORE))
        .thenReturn(alertRows);

    var dashboard = service.getDashboard(12L, Provider.SOFASCORE);

    assertThat(dashboard.dataQuality().status()).isEqualTo(DataQualityStatus.NEEDS_ATTENTION);
    assertThat(dashboard.executions().sampledExecutions()).isEqualTo(3);
    assertThat(dashboard.executions().completed()).isEqualTo(1);
    assertThat(dashboard.executions().partialFailure()).isEqualTo(1);
    assertThat(dashboard.executions().failed()).isEqualTo(1);
    assertThat(dashboard.executions().completionRatePercent()).isEqualByComparingTo("33.33");
    assertThat(dashboard.executions().averageDurationSeconds()).isEqualByComparingTo("33.33");
    assertThat(dashboard.monitoringAlerts().open()).isEqualTo(1);
    assertThat(dashboard.monitoringAlerts().acknowledged()).isEqualTo(1);
    assertThat(dashboard.issueCountsByCode()).containsEntry("EXPECTED_GOALS_INCOMPLETE", 1L);

    verify(dataQuality).assess(12L, Provider.SOFASCORE);
    verify(executions).findTop100BySeasonIdOrderByCreatedAtDesc(12L);
    verifyNoMoreInteractions(dataQuality, executions);
  }

  @Test
  void returnsZeroRatesAndNullDurationWhenNoExecutionHistoryExists() {
    when(dataQuality.assess(12L, Provider.SOFASCORE)).thenReturn(qualityReport());
    when(executions.findTop100BySeasonIdOrderByCreatedAtDesc(12L)).thenReturn(List.of());
    when(alerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(12L, Provider.SOFASCORE))
        .thenReturn(List.of());

    var dashboard = service.getDashboard(12L, Provider.SOFASCORE);

    assertThat(dashboard.executions().completionRatePercent()).isEqualByComparingTo("0.00");
    assertThat(dashboard.executions().averageDurationSeconds()).isNull();
    assertThat(dashboard.recentExecutions()).isEmpty();
  }

  private SeasonAnalyticsDataQualityReport qualityReport() {
    return new SeasonAnalyticsDataQualityReport(
        12L,
        Provider.SOFASCORE,
        DataQualityStatus.NEEDS_ATTENTION,
        10,
        5,
        0,
        BigDecimal.valueOf(100),
        5,
        3,
        2,
        BigDecimal.valueOf(60),
        8,
        6,
        2,
        2,
        BigDecimal.valueOf(80),
        BigDecimal.valueOf(75),
        List.of("Expected goals incomplete"),
        List.of(
            new DataQualityIssue(
                "EXPECTED_GOALS_INCOMPLETE",
                "HIGH",
                9L,
                "Home",
                "Away",
                "Missing home expected-goals observation")),
        1,
        1,
        false,
        NOW);
  }

  private SeasonDataQualityExecution execution(
      SeasonDataQualityExecutionStatus status, Instant startedAt, Instant completedAt) {
    SeasonDataQualityExecution item =
        new SeasonDataQualityExecution(
            "group", 12L, Provider.SOFASCORE, true, 100, 1, null, startedAt);
    if (status == SeasonDataQualityExecutionStatus.FAILED) {
      item.fail("sample failure", completedAt);
    } else {
      item.complete(
          status,
          2,
          1,
          status == SeasonDataQualityExecutionStatus.PARTIAL_FAILURE ? 1 : 0,
          2,
          1,
          1,
          status == SeasonDataQualityExecutionStatus.PARTIAL_FAILURE ? 1 : 0,
          "{}",
          completedAt);
    }
    return item;
  }

  private ModelMonitoringAlert alert(ModelMonitoringAlertStatus status) {
    ModelMonitoringAlert alert = mock(ModelMonitoringAlert.class);
    when(alert.getStatus()).thenReturn(status);
    return alert;
  }
}
