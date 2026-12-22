package com.h2football.module.analytics.application;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.DataQualityIssue;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.SeasonAnalyticsDataQualityReport;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlertStatus;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.ModelMonitoringAlertRepository;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonDataQualityOperationsDashboardApplicationService {
  private static final int RECENT_EXECUTION_LIMIT = 10;
  private static final int EXECUTION_SAMPLE_LIMIT = 100;

  private final SeasonAnalyticsDataQualityApplicationService dataQuality;
  private final SeasonDataQualityExecutionRepository executions;
  private final ModelMonitoringAlertRepository monitoringAlerts;
  private final Clock clock;

  public SeasonDataQualityOperationsDashboardApplicationService(
      SeasonAnalyticsDataQualityApplicationService dataQuality,
      SeasonDataQualityExecutionRepository executions,
      ModelMonitoringAlertRepository monitoringAlerts,
      Clock clock) {
    this.dataQuality = dataQuality;
    this.executions = executions;
    this.monitoringAlerts = monitoringAlerts;
    this.clock = clock;
  }

  public OperationsDashboard getDashboard(Long seasonId, Provider provider) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }

    SeasonAnalyticsDataQualityReport quality = dataQuality.assess(seasonId, provider);
    List<SeasonDataQualityExecution> history =
        executions.findTop100BySeasonIdOrderByCreatedAtDesc(seasonId);
    Map<SeasonDataQualityExecutionStatus, Long> counts =
        history.stream()
            .collect(
                Collectors.groupingBy(
                    SeasonDataQualityExecution::getStatus, Collectors.counting()));

    long completed = count(counts, SeasonDataQualityExecutionStatus.COMPLETED);
    long partial = count(counts, SeasonDataQualityExecutionStatus.PARTIAL_FAILURE);
    long failed = count(counts, SeasonDataQualityExecutionStatus.FAILED);
    long running = count(counts, SeasonDataQualityExecutionStatus.RUNNING);
    long terminal = completed + partial + failed;
    long success = completed;
    BigDecimal completionRate = percentage(completed, terminal);

    BigDecimal averageDurationSeconds = averageDurationSeconds(history);
    List<ExecutionSummary> recent =
        history.stream().limit(RECENT_EXECUTION_LIMIT).map(ExecutionSummary::from).toList();

    List<ModelMonitoringAlert> alerts =
        monitoringAlerts.findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(seasonId, provider);
    long openAlerts =
        alerts.stream()
            .filter(alert -> alert.getStatus() == ModelMonitoringAlertStatus.OPEN)
            .count();
    long acknowledgedAlerts =
        alerts.stream()
            .filter(alert -> alert.getStatus() == ModelMonitoringAlertStatus.ACKNOWLEDGED)
            .count();

    Map<String, Long> issueCounts =
        quality.issues().stream()
            .collect(Collectors.groupingBy(DataQualityIssue::code, Collectors.counting()));

    return new OperationsDashboard(
        seasonId,
        provider,
        quality,
        new ExecutionMetrics(
            history.size(),
            EXECUTION_SAMPLE_LIMIT,
            completed,
            partial,
            failed,
            running,
            terminal,
            completionRate,
            averageDurationSeconds,
            history.isEmpty() ? null : history.get(0).getStartedAt(),
            history.isEmpty() ? null : history.get(0).getStatus().name()),
        new AlertMetrics(openAlerts, acknowledgedAlerts, alerts.size()),
        issueCounts,
        recent,
        Instant.now(clock));
  }

  private long count(
      Map<SeasonDataQualityExecutionStatus, Long> counts, SeasonDataQualityExecutionStatus status) {
    return counts.getOrDefault(status, 0L);
  }

  private BigDecimal averageDurationSeconds(List<SeasonDataQualityExecution> history) {
    List<Long> durations =
        history.stream()
            .filter(item -> item.getCompletedAt() != null && item.getStartedAt() != null)
            .map(item -> Duration.between(item.getStartedAt(), item.getCompletedAt()).toMillis())
            .filter(value -> value >= 0)
            .toList();
    if (durations.isEmpty()) return null;
    BigDecimal total =
        durations.stream().map(BigDecimal::valueOf).reduce(BigDecimal.ZERO, BigDecimal::add);
    return total.divide(BigDecimal.valueOf(durations.size() * 1000L), 2, RoundingMode.HALF_UP);
  }

  private BigDecimal percentage(long numerator, long denominator) {
    if (denominator == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    return BigDecimal.valueOf(numerator)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
  }

  public record OperationsDashboard(
      Long seasonId,
      Provider provider,
      SeasonAnalyticsDataQualityReport dataQuality,
      ExecutionMetrics executions,
      AlertMetrics monitoringAlerts,
      Map<String, Long> issueCountsByCode,
      List<ExecutionSummary> recentExecutions,
      Instant generatedAt) {}

  public record ExecutionMetrics(
      int sampledExecutions,
      int sampleLimit,
      long completed,
      long partialFailure,
      long failed,
      long running,
      long terminal,
      BigDecimal completionRatePercent,
      BigDecimal averageDurationSeconds,
      Instant latestStartedAt,
      String latestStatus) {}

  public record AlertMetrics(long open, long acknowledged, long total) {}

  public record ExecutionSummary(
      Long id,
      String status,
      boolean dryRun,
      int attemptNumber,
      Instant startedAt,
      Instant completedAt,
      int statisticsCandidates,
      int statisticsSynchronized,
      int statisticsFailed,
      int analyticsCandidates,
      int analyticsReady,
      int analyticsInsufficient,
      int analyticsFailed,
      String lastError) {
    static ExecutionSummary from(SeasonDataQualityExecution item) {
      return new ExecutionSummary(
          item.getId(),
          item.getStatus().name(),
          item.isDryRun(),
          item.getAttemptNumber(),
          item.getStartedAt(),
          item.getCompletedAt(),
          item.getStatisticsCandidates(),
          item.getStatisticsSynchronized(),
          item.getStatisticsFailed(),
          item.getAnalyticsCandidates(),
          item.getAnalyticsReady(),
          item.getAnalyticsInsufficient(),
          item.getAnalyticsFailed(),
          item.getLastError());
    }
  }
}
