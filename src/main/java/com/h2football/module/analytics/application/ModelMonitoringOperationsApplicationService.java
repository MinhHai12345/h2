package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.analytics.domain.model.ModelMonitoringStatus;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.ModelMonitoringRunRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelMonitoringOperationsApplicationService {
  private final ModelDegradationMonitoringApplicationService monitoring;
  private final ModelMonitoringRunRepository runs;
  private final ModelMonitoringAlertRepository alerts;
  private final Clock clock;

  @Autowired
  public ModelMonitoringOperationsApplicationService(
      ModelDegradationMonitoringApplicationService monitoring,
      ModelMonitoringRunRepository runs,
      ModelMonitoringAlertRepository alerts) {
    this(monitoring, runs, alerts, Clock.systemUTC());
  }

  ModelMonitoringOperationsApplicationService(
      ModelDegradationMonitoringApplicationService monitoring,
      ModelMonitoringRunRepository runs,
      ModelMonitoringAlertRepository alerts,
      Clock clock) {
    this.monitoring = monitoring;
    this.runs = runs;
    this.alerts = alerts;
    this.clock = clock;
  }

  @Transactional
  public ModelDegradationMonitoringApplicationService.ModelMonitoringReport monitor(
      Long seasonId, Provider provider, int windowSize, java.math.BigDecimal thresholdPercent) {
    var report = monitoring.monitor(seasonId, provider, windowSize, thresholdPercent);
    Instant now = clock.instant();
    var brier = report.brierScore();
    var goalMae = report.expectedGoalsMae();
    runs.save(
        new ModelMonitoringRun(
            report.seasonId(),
            report.provider(),
            report.modelVersion(),
            ModelMonitoringStatus.valueOf(report.status().name()),
            report.windowSize(),
            report.thresholdPercent(),
            report.evaluatedMatchCount(),
            brier == null ? null : brier.baselineAverage(),
            brier == null ? null : brier.recentAverage(),
            brier == null ? null : brier.increasePercent(),
            goalMae == null ? null : goalMae.baselineAverage(),
            goalMae == null ? null : goalMae.recentAverage(),
            goalMae == null ? null : goalMae.increasePercent(),
            now));
    if (report.degradationDetected()) {
      recordAlert(report, "BRIER_SCORE", report.brierScore(), now);
      recordAlert(report, "EXPECTED_GOALS_MAE", report.expectedGoalsMae(), now);
    }
    return report;
  }

  private void recordAlert(
      ModelDegradationMonitoringApplicationService.ModelMonitoringReport report,
      String metric,
      ModelDegradationMonitoringApplicationService.MetricComparison comparison,
      Instant now) {
    if (comparison == null || !comparison.degraded()) return;
    ModelMonitoringAlert alert =
        alerts
            .findBySeasonIdAndProviderAndModelVersionAndMetricKey(
                report.seasonId(), report.provider(), report.modelVersion(), metric)
            .orElseGet(
                () ->
                    new ModelMonitoringAlert(
                        report.seasonId(),
                        report.provider(),
                        report.modelVersion(),
                        metric,
                        comparison.baselineAverage(),
                        comparison.recentAverage(),
                        comparison.increasePercent(),
                        now));
    if (alert.getId() != null) {
      alert.recordDetection(
          comparison.baselineAverage(),
          comparison.recentAverage(),
          comparison.increasePercent(),
          now);
    }
    alerts.save(alert);
  }

  @Transactional(readOnly = true)
  public List<ModelMonitoringRun> history(Long seasonId, Provider provider) {
    return runs.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(seasonId, provider);
  }

  @Transactional(readOnly = true)
  public List<ModelMonitoringAlert> alerts(Long seasonId, Provider provider) {
    return alerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(seasonId, provider);
  }

  @Transactional
  public ModelMonitoringAlert acknowledge(Long alertId, String actor) {
    ModelMonitoringAlert alert =
        alerts
            .findById(alertId)
            .orElseThrow(() -> new IllegalArgumentException("Monitoring alert not found"));
    alert.acknowledge(actor, clock.instant());
    return alert;
  }

  @Transactional
  public ModelMonitoringAlert resolve(Long alertId, String actor) {
    ModelMonitoringAlert alert =
        alerts
            .findById(alertId)
            .orElseThrow(() -> new IllegalArgumentException("Monitoring alert not found"));
    alert.resolve(actor, clock.instant());
    return alert;
  }
}
