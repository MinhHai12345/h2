package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelActivationAction;
import com.h2football.module.analytics.domain.model.ModelActivationHistory;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.analytics.domain.model.ModelMonitoringStatus;
import com.h2football.module.analytics.domain.repository.ModelActivationHistoryRepository;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.ModelMonitoringRunRepository;
import com.h2football.module.analytics.scheduling.ModelMonitoringAutomationProperties;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelMonitoringOperationsApplicationService {
  private static final Logger log = LoggerFactory.getLogger(ModelMonitoringOperationsApplicationService.class);
  private final ModelDegradationMonitoringApplicationService monitoring;
  private final ModelMonitoringRunRepository runs;
  private final ModelMonitoringAlertRepository alerts;
  private final Clock clock;
  private final ModelAutomaticRollbackApplicationService automaticRollback;
  private final ModelActivationHistoryRepository activationHistory;
  private final ModelMonitoringAutomationProperties automation;

  @Autowired
  public ModelMonitoringOperationsApplicationService(
      ModelDegradationMonitoringApplicationService monitoring,
      ModelMonitoringRunRepository runs,
      ModelMonitoringAlertRepository alerts,
      ModelAutomaticRollbackApplicationService automaticRollback,
      ModelActivationHistoryRepository activationHistory,
      ModelMonitoringAutomationProperties automation) {
    this(monitoring, runs, alerts, Clock.systemUTC(), automaticRollback, activationHistory, automation);
  }

  ModelMonitoringOperationsApplicationService(
      ModelDegradationMonitoringApplicationService monitoring,
      ModelMonitoringRunRepository runs,
      ModelMonitoringAlertRepository alerts,
      Clock clock) {
    this(monitoring, runs, alerts, clock, null, null, new ModelMonitoringAutomationProperties());
  }

  ModelMonitoringOperationsApplicationService(
      ModelDegradationMonitoringApplicationService monitoring,
      ModelMonitoringRunRepository runs,
      ModelMonitoringAlertRepository alerts,
      Clock clock,
      ModelAutomaticRollbackApplicationService automaticRollback,
      ModelActivationHistoryRepository activationHistory,
      ModelMonitoringAutomationProperties automation) {
    this.monitoring = monitoring;
    this.runs = runs;
    this.alerts = alerts;
    this.clock = clock;
    this.automaticRollback = automaticRollback;
    this.activationHistory = activationHistory;
    this.automation = automation;
  }

  @Transactional
  public ModelDegradationMonitoringApplicationService.ModelMonitoringReport monitor(
      Long seasonId, Provider provider, int windowSize, java.math.BigDecimal thresholdPercent) {
    var report = monitoring.monitor(seasonId, provider, windowSize, thresholdPercent);
    Instant now = clock.instant();
    var brier = report.brierScore();
    var goalMae = report.expectedGoalsMae();
    runs.save(new ModelMonitoringRun(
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
      attemptAutomaticRollback(report);
    }
    return report;
  }

 
  private void attemptAutomaticRollback(
      ModelDegradationMonitoringApplicationService.ModelMonitoringReport report) {
    if (!automation.isAutomaticRollbackEnabled() || automaticRollback == null || activationHistory == null) return;
    int requiredRuns = automation.getConsecutiveDegradationRuns();
    if (requiredRuns < 2 || requiredRuns > 20) {
      log.error("Automatic rollback is disabled because consecutiveDegradationRuns must be between 2 and 20");
      return;
    }
    List<ModelMonitoringRun> recentRuns = runs.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(
        report.seasonId(), report.provider());
    int consecutive = 0;
    for (ModelMonitoringRun run : recentRuns) {
      if (run.getStatus() != ModelMonitoringStatus.DEGRADATION_DETECTED
          || !report.modelVersion().equals(run.getModelVersion())) break;
      consecutive++;
      if (consecutive >= requiredRuns) break;
    }
    if (consecutive < requiredRuns) return;

    List<ModelActivationHistory> history = activationHistory
        .findAllByProviderOrderByActivatedAtDescIdDesc(report.provider());
    if (history.isEmpty()) return;
    ModelActivationHistory latest = history.get(0);
    if (latest.getAction() != ModelActivationAction.PROMOTE
        || !report.modelVersion().equals(latest.getActiveModelVersion())
        || latest.getPreviousModelVersion() == null
        || latest.getPreviousModelVersion().isBlank()) {
      log.warn("Automatic rollback skipped: no immediately preceding promotion target is available for provider {}",
          report.provider());
      return;
    }
    try {
      automaticRollback.rollback(report.provider(), latest.getPreviousModelVersion(), report.modelVersion(),
          "system:model-monitoring",
          "Automatic rollback after " + consecutive
              + " consecutive degradation monitoring runs for model " + report.modelVersion());
      log.warn("Automatic model rollback completed for provider {} from {} to {} after {} consecutive degradation runs",
          report.provider(), report.modelVersion(), latest.getPreviousModelVersion(), consecutive);
    } catch (IllegalArgumentException | IllegalStateException exception) {
      log.error("Automatic model rollback was blocked for provider {} and model {}: {}",
          report.provider(), report.modelVersion(), exception.getMessage());
    }
  }

  private void recordAlert(
      ModelDegradationMonitoringApplicationService.ModelMonitoringReport report,
      String metric,
      ModelDegradationMonitoringApplicationService.MetricComparison comparison,
      Instant now) {
    if (comparison == null || !comparison.degraded()) return;
    ModelMonitoringAlert alert = alerts.findBySeasonIdAndProviderAndModelVersionAndMetricKey(
        report.seasonId(), report.provider(), report.modelVersion(), metric)
        .orElseGet(() -> new ModelMonitoringAlert(
            report.seasonId(), report.provider(), report.modelVersion(), metric,
            comparison.baselineAverage(), comparison.recentAverage(),
            comparison.increasePercent(), now));
    if (alert.getId() != null) {
      alert.recordDetection(
          comparison.baselineAverage(), comparison.recentAverage(),
          comparison.increasePercent(), now);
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
    ModelMonitoringAlert alert = alerts.findById(alertId)
        .orElseThrow(() -> new IllegalArgumentException("Monitoring alert not found"));
    alert.acknowledge(actor, clock.instant());
    return alert;
  }

  @Transactional
  public ModelMonitoringAlert resolve(Long alertId, String actor) {
    ModelMonitoringAlert alert = alerts.findById(alertId)
        .orElseThrow(() -> new IllegalArgumentException("Monitoring alert not found"));
    alert.resolve(actor, clock.instant());
    return alert;
  }
}
