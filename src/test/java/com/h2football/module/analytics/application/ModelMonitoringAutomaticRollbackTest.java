package com.h2football.module.analytics.application;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.domain.model.*;
import com.h2football.module.analytics.domain.repository.*;
import com.h2football.module.analytics.scheduling.ModelMonitoringAutomationProperties;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ModelMonitoringAutomaticRollbackTest {
  @Test
  void rollsBackOnlyAfterConfiguredConsecutiveDegradationRuns() {
    var monitoring = mock(ModelDegradationMonitoringApplicationService.class);
    var runs = mock(ModelMonitoringRunRepository.class);
    var alerts = mock(ModelMonitoringAlertRepository.class);
    var rollback = mock(ModelAutomaticRollbackApplicationService.class);
    var history = mock(ModelActivationHistoryRepository.class);
    var properties = new ModelMonitoringAutomationProperties();
    properties.setAutomaticRollbackEnabled(true);
    properties.setConsecutiveDegradationRuns(2);
    var now = Instant.parse("2026-12-22T10:00:00Z");
    var report = new ModelDegradationMonitoringApplicationService.ModelMonitoringReport(
        9L, Provider.SOFASCORE, "v2",
        ModelDegradationMonitoringApplicationService.MonitoringStatus.DEGRADATION_DETECTED,
        2, new BigDecimal("25"), 4,
        new ModelDegradationMonitoringApplicationService.MetricComparison(
            new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("100"), 2, 2, true),
        null, true, "degraded");
    when(monitoring.monitor(9L, Provider.SOFASCORE, 2, new BigDecimal("25"))).thenReturn(report);
    when(alerts.findBySeasonIdAndProviderAndModelVersionAndMetricKey(anyLong(), any(), anyString(), anyString()))
        .thenReturn(Optional.empty());
    when(runs.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(9L, Provider.SOFASCORE))
        .thenReturn(List.of(run(now, "v2"), run(now.minusSeconds(60), "v2")));
    when(history.findAllByProviderOrderByActivatedAtDescIdDesc(Provider.SOFASCORE))
        .thenReturn(List.of(new ModelActivationHistory(Provider.SOFASCORE, "v1", "v2",
            ModelActivationAction.PROMOTE, "reviewer", "approved promotion", 9L, 4, now)));

    var service = new ModelMonitoringOperationsApplicationService(
        monitoring, runs, alerts, Clock.fixed(now, ZoneOffset.UTC), rollback, history, properties);
    service.monitor(9L, Provider.SOFASCORE, 2, new BigDecimal("25"));

    verify(rollback).rollback(eq(Provider.SOFASCORE), eq("v1"), eq("v2"),
        eq("system:model-monitoring"), contains("2 consecutive degradation"));
  }

  @Test
  void keepsAutomaticRollbackDisabledByDefault() {
    var monitoring = mock(ModelDegradationMonitoringApplicationService.class);
    var runs = mock(ModelMonitoringRunRepository.class);
    var alerts = mock(ModelMonitoringAlertRepository.class);
    var rollback = mock(ModelAutomaticRollbackApplicationService.class);
    var history = mock(ModelActivationHistoryRepository.class);
    var report = new ModelDegradationMonitoringApplicationService.ModelMonitoringReport(
        9L, Provider.SOFASCORE, "v2",
        ModelDegradationMonitoringApplicationService.MonitoringStatus.DEGRADATION_DETECTED,
        2, new BigDecimal("25"), 4,
        new ModelDegradationMonitoringApplicationService.MetricComparison(
            new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("100"), 2, 2, true),
        null, true, "degraded");
    when(monitoring.monitor(anyLong(), any(), anyInt(), any())).thenReturn(report);
    when(alerts.findBySeasonIdAndProviderAndModelVersionAndMetricKey(anyLong(), any(), anyString(), anyString()))
        .thenReturn(Optional.empty());
    var service = new ModelMonitoringOperationsApplicationService(
        monitoring, runs, alerts, Clock.systemUTC(), rollback, history,
        new ModelMonitoringAutomationProperties());
    service.monitor(9L, Provider.SOFASCORE, 2, new BigDecimal("25"));
    verifyNoInteractions(rollback, history);
  }

  private ModelMonitoringRun run(Instant checkedAt, String version) {
    return new ModelMonitoringRun(9L, Provider.SOFASCORE, version,
        ModelMonitoringStatus.DEGRADATION_DETECTED, 2, new BigDecimal("25"), 4,
        new BigDecimal("0.1"), new BigDecimal("0.2"), new BigDecimal("100"),
        null, null, null, checkedAt);
  }
}
