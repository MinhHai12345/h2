package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelActivationHistory;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelPromotionApprovalStatus;
import com.h2football.module.analytics.domain.repository.ModelActivationHistoryRepository;
import com.h2football.module.analytics.domain.repository.ModelArtifactRepository;
import com.h2football.module.analytics.domain.repository.ModelPromotionApprovalRepository;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlertStatus;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.analytics.domain.model.ModelMonitoringStatus;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.ModelMonitoringRunRepository;
import com.h2football.module.analytics.scheduling.ModelMonitoringAutomationProperties;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class AnalyticsOperationsDashboardApplicationService {
  private final ModelRegistryApplicationService registry;
  private final ModelMonitoringRunRepository monitoringRuns;
  private final ModelMonitoringAlertRepository monitoringAlerts;
  private final ModelEvaluationApplicationService evaluation;
  private final ModelArtifactRepository artifacts;
  private final ModelPromotionApprovalRepository approvals;
  private final ModelActivationHistoryRepository activationHistory;
  private final ModelPredictionDriftApplicationService predictionDrift;
  private final ModelMonitoringAutomationProperties monitoringProperties;

  AnalyticsOperationsDashboardApplicationService(
      ModelRegistryApplicationService registry,
      ModelMonitoringRunRepository monitoringRuns,
      ModelMonitoringAlertRepository monitoringAlerts,
      ModelEvaluationApplicationService evaluation) {
    this(registry, monitoringRuns, monitoringAlerts, evaluation, null, null, null, null, null);
  }

  @Autowired
  public AnalyticsOperationsDashboardApplicationService(
      ModelRegistryApplicationService registry,
      ModelMonitoringRunRepository monitoringRuns,
      ModelMonitoringAlertRepository monitoringAlerts,
      ModelEvaluationApplicationService evaluation,
      ModelArtifactRepository artifacts,
      ModelPromotionApprovalRepository approvals,
      ModelActivationHistoryRepository activationHistory,
      ModelPredictionDriftApplicationService predictionDrift,
      ModelMonitoringAutomationProperties monitoringProperties) {
    this.registry = registry;
    this.monitoringRuns = monitoringRuns;
    this.monitoringAlerts = monitoringAlerts;
    this.evaluation = evaluation;
    this.artifacts = artifacts;
    this.approvals = approvals;
    this.activationHistory = activationHistory;
    this.predictionDrift = predictionDrift;
    this.monitoringProperties = monitoringProperties;
  }

  public AnalyticsOperationsDashboard getDashboard(Long seasonId, Provider provider) {
    validate(seasonId, provider);

    List<ModelRegistryEntry> entries = registry.findByProvider(provider);
    List<ModelRegistryEntry> champions = entries.stream()
        .filter(entry -> entry.getStatus() == ModelRegistryStatus.CHAMPION)
        .toList();
    if (champions.size() > 1) {
      throw new IllegalStateException("Multiple Champion models are registered for provider");
    }
    ModelRegistryEntry champion = champions.isEmpty() ? null : champions.get(0);

    List<ModelMonitoringRun> runs =
        monitoringRuns.findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(seasonId, provider);
    ModelMonitoringRun latestRun = runs.isEmpty() ? null : runs.get(0);

    List<ModelMonitoringAlert> alerts =
        monitoringAlerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(seasonId, provider);
    AlertSummary alertSummary = new AlertSummary(
        count(alerts, ModelMonitoringAlertStatus.OPEN),
        count(alerts, ModelMonitoringAlertStatus.ACKNOWLEDGED),
        count(alerts, ModelMonitoringAlertStatus.RESOLVED),
        alerts.size());

    List<ModelEvaluationApplicationService.ModelEvaluationReport> reports =
        evaluation.findSeasonEvaluation(seasonId, provider);
    int predictionSnapshots = reports.stream()
        .mapToInt(ModelEvaluationApplicationService.ModelEvaluationReport::predictionSnapshots).sum();
    int evaluatedSnapshots = reports.stream()
        .mapToInt(ModelEvaluationApplicationService.ModelEvaluationReport::evaluatedSnapshots).sum();
    int pendingSnapshots = reports.stream()
        .mapToInt(ModelEvaluationApplicationService.ModelEvaluationReport::pendingSnapshots).sum();
    int goalMetricSnapshots = reports.stream()
        .mapToInt(ModelEvaluationApplicationService.ModelEvaluationReport::goalMetricSnapshots).sum();

    List<ModelPerformanceSummary> modelPerformance = reports.stream()
        .map(report -> new ModelPerformanceSummary(
            report.modelVersion(), report.predictionSnapshots(), report.evaluatedSnapshots(),
            report.pendingSnapshots(), report.goalMetricSnapshots(), report.averageBrierScore(),
            report.averageLogLoss(), report.meanAbsoluteGoalError(),
            report.averagePoissonGoalLogLoss()))
        .toList();

    ChampionSummary championSummary = champion == null ? null : new ChampionSummary(
        champion.getModelVersion(), champion.getDescription(), champion.getPromotedAt());

    MonitoringSummary monitoringSummary = latestRun == null ? null : new MonitoringSummary(
        latestRun.getStatus(), latestRun.getModelVersion(), latestRun.getCheckedAt(),
        latestRun.getEvaluatedMatchCount(), latestRun.getWindowSize(),
        latestRun.getThresholdPercent(), latestRun.getBrierBaseline(),
        latestRun.getBrierRecent(), latestRun.getBrierIncreasePercent(),
        latestRun.getGoalMaeBaseline(), latestRun.getGoalMaeRecent(),
        latestRun.getGoalMaeIncreasePercent());

    GovernanceSummary governance = artifacts == null
        ? new GovernanceSummary(0, 0, 0, 0, 0, null)
        : new GovernanceSummary(
            artifacts.countByProvider(provider),
            approvals.countByProviderAndStatus(provider, ModelPromotionApprovalStatus.REQUESTED),
            approvals.countByProviderAndStatus(provider, ModelPromotionApprovalStatus.APPROVED),
            approvals.countByProviderAndStatus(provider, ModelPromotionApprovalStatus.REJECTED),
            approvals.countByProviderAndStatus(provider, ModelPromotionApprovalStatus.COMPLETED),
            activationHistory.findAllByProviderOrderByActivatedAtDescIdDesc(provider).stream()
                .findFirst().orElse(null));
    PredictionDriftSummary driftSummary = predictionDrift == null ? null
        : toDriftSummary(predictionDrift.detect(seasonId, provider,
            monitoringProperties.getDriftWindowSize(), monitoringProperties.getDriftThreshold()));
    return new AnalyticsOperationsDashboard(
        seasonId, provider, championSummary, monitoringSummary, alertSummary,
        new EvaluationCoverage(predictionSnapshots, evaluatedSnapshots, pendingSnapshots,
            goalMetricSnapshots, percentage(evaluatedSnapshots, predictionSnapshots)),
        modelPerformance, governance, driftSummary, Instant.now());
  }

  private PredictionDriftSummary toDriftSummary(
      ModelPredictionDriftApplicationService.PredictionDriftReport report) {
    return new PredictionDriftSummary(report.status(), report.modelVersion(), report.windowSize(),
        report.predictionCount(), report.outcomeProbabilityShift(), report.expectedGoalsShift(),
        report.recentAverageBrierScore(), report.message());
  }

  private int count(List<ModelMonitoringAlert> alerts, ModelMonitoringAlertStatus status) {
    return (int) alerts.stream().filter(alert -> alert.getStatus() == status).count();
  }

  private BigDecimal percentage(int numerator, int denominator) {
    if (denominator == 0) return BigDecimal.ZERO.setScale(2);
    return BigDecimal.valueOf(numerator)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(denominator), 2, java.math.RoundingMode.HALF_UP);
  }

  private void validate(Long seasonId, Provider provider) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
  }

  public record AnalyticsOperationsDashboard(
      Long seasonId,
      Provider provider,
      ChampionSummary champion,
      MonitoringSummary latestMonitoring,
      AlertSummary alerts,
      EvaluationCoverage evaluationCoverage,
      List<ModelPerformanceSummary> modelPerformance,
      GovernanceSummary governance,
      PredictionDriftSummary predictionDrift,
      Instant generatedAt) {}

  public record GovernanceSummary(
      long registeredArtifactCount,
      long promotionRequestsPendingReview,
      long promotionRequestsApproved,
      long promotionRequestsRejected,
      long promotionRequestsCompleted,
      ModelActivationHistory latestActivation) {}

  public record PredictionDriftSummary(
      ModelPredictionDriftApplicationService.DriftStatus status, String modelVersion,
      int windowSize, int predictionCount, BigDecimal outcomeProbabilityShift,
      BigDecimal expectedGoalsShift, BigDecimal recentAverageBrierScore, String message) {}

  public record ChampionSummary(String modelVersion, String description, Instant promotedAt) {}

  public record MonitoringSummary(
      ModelMonitoringStatus status,
      String modelVersion,
      Instant checkedAt,
      int evaluatedMatchCount,
      int windowSize,
      BigDecimal thresholdPercent,
      BigDecimal brierBaseline,
      BigDecimal brierRecent,
      BigDecimal brierIncreasePercent,
      BigDecimal goalMaeBaseline,
      BigDecimal goalMaeRecent,
      BigDecimal goalMaeIncreasePercent) {}

  public record AlertSummary(int open, int acknowledged, int resolved, int total) {}

  public record EvaluationCoverage(
      int predictionSnapshots,
      int evaluatedSnapshots,
      int pendingSnapshots,
      int goalMetricSnapshots,
      BigDecimal evaluationRatePercent) {}

  public record ModelPerformanceSummary(
      String modelVersion,
      int predictionSnapshots,
      int evaluatedSnapshots,
      int pendingSnapshots,
      int goalMetricSnapshots,
      BigDecimal averageBrierScore,
      BigDecimal averageLogLoss,
      BigDecimal meanAbsoluteGoalError,
      BigDecimal averagePoissonGoalLogLoss) {}
}
