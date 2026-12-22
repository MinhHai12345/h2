package com.h2football.module.analytics.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityRemediationApplicationService.RemediationResult;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SeasonDataQualityExecutionApplicationService {
  private static final Logger log =
      LoggerFactory.getLogger(SeasonDataQualityExecutionApplicationService.class);
  private static final int MAX_RETRIES = 3;

  private final SeasonDataQualityExecutionRepository executions;
  private final SeasonAnalyticsDataQualityRemediationApplicationService remediation;
  private final SeasonDataQualitySnapshotApplicationService snapshots;
  private final ObjectMapper objectMapper;
  private final Clock clock;

  public SeasonDataQualityExecutionApplicationService(
      SeasonDataQualityExecutionRepository executions,
      SeasonAnalyticsDataQualityRemediationApplicationService remediation,
      SeasonDataQualitySnapshotApplicationService snapshots,
      ObjectMapper objectMapper,
      Clock clock) {
    this.executions = executions;
    this.remediation = remediation;
    this.snapshots = snapshots;
    this.objectMapper = objectMapper;
    this.clock = clock;
  }

  public List<ExecutionResponse> executeScheduledBatch(
      List<Long> seasonIds, int limit, boolean dryRun) {
    if (seasonIds == null || seasonIds.isEmpty()) {
      throw new IllegalArgumentException("At least one season is required");
    }
    if (limit < 1 || limit > 500) {
      throw new IllegalArgumentException("limit must be between 1 and 500");
    }
    String groupId = UUID.randomUUID().toString();
    return seasonIds.stream()
        .distinct()
        .map(seasonId -> executeSeason(groupId, seasonId, limit, dryRun, 1, null))
        .toList();
  }

  public ExecutionResponse retry(Long executionId) {
    SeasonDataQualityExecution previous =
        executions
            .findById(executionId)
            .orElseThrow(() -> new IllegalArgumentException("Execution not found: " + executionId));
    if (previous.getStatus() != SeasonDataQualityExecutionStatus.FAILED
        && previous.getStatus() != SeasonDataQualityExecutionStatus.PARTIAL_FAILURE) {
      throw new IllegalStateException("Only failed or partially failed executions can be retried");
    }
    Long rootExecutionId =
        previous.getRetryOfExecutionId() == null
            ? previous.getId()
            : previous.getRetryOfExecutionId();
    long retries = executions.countByRetryOfExecutionId(rootExecutionId);
    if (retries >= MAX_RETRIES) {
      throw new IllegalStateException(
          "Maximum retry count reached for execution " + rootExecutionId);
    }
    return executeSeason(
        previous.getExecutionGroupId(),
        previous.getSeasonId(),
        previous.getBatchLimit(),
        previous.isDryRun(),
        Math.toIntExact(retries + 2),
        rootExecutionId);
  }

  public List<ExecutionResponse> findRecent(Long seasonId) {
    List<SeasonDataQualityExecution> rows =
        seasonId == null
            ? executions.findTop100ByOrderByCreatedAtDesc()
            : executions.findTop100BySeasonIdOrderByCreatedAtDesc(seasonId);
    return rows.stream().map(ExecutionResponse::from).toList();
  }

  public ExecutionResponse get(Long executionId) {
    return executions
        .findById(executionId)
        .map(ExecutionResponse::from)
        .orElseThrow(() -> new IllegalArgumentException("Execution not found: " + executionId));
  }

  private ExecutionResponse executeSeason(
      String groupId, Long seasonId, int limit, boolean dryRun, int attempt, Long retryOf) {
    Instant startedAt = Instant.now(clock);
    SeasonDataQualityExecution execution =
        executions.saveAndFlush(
            new SeasonDataQualityExecution(
                groupId, seasonId, Provider.SOFASCORE, dryRun, limit, attempt, retryOf, startedAt));
    try {
      RemediationResult result = remediation.remediate(seasonId, Provider.SOFASCORE, limit, dryRun);
      SeasonDataQualityExecutionStatus status =
          result.statisticsFailedMatches() > 0 || result.analyticsFailed() > 0
              ? SeasonDataQualityExecutionStatus.PARTIAL_FAILURE
              : SeasonDataQualityExecutionStatus.COMPLETED;
      execution.complete(
          status,
          result.statisticsCandidatesSelected(),
          result.statisticsMatchesSynchronized(),
          result.statisticsFailedMatches(),
          result.analyticsCandidatesFound(),
          result.analyticsReady(),
          result.analyticsInsufficientData(),
          result.analyticsFailed(),
          serialize(result),
          Instant.now(clock));
    } catch (RuntimeException exception) {
      execution.fail(safeMessage(exception), Instant.now(clock));
    }
    SeasonDataQualityExecution saved = executions.save(execution);
    try {
      snapshots.capture(saved.getId(), seasonId, Provider.SOFASCORE);
    } catch (RuntimeException exception) {
      log.error(
          "Unable to capture season data-quality snapshot: executionId={}, seasonId={}",
          saved.getId(),
          seasonId,
          exception);
    }
    return ExecutionResponse.from(saved);
  }

  private String serialize(RemediationResult result) {
    try {
      return objectMapper.writeValueAsString(result);
    } catch (JsonProcessingException exception) {
      throw new IllegalStateException(
          "Unable to serialize data-quality execution result", exception);
    }
  }

  private String safeMessage(RuntimeException exception) {
    return exception.getMessage() == null
        ? exception.getClass().getSimpleName()
        : exception.getMessage();
  }

  public record ExecutionResponse(
      Long id,
      String executionGroupId,
      Long seasonId,
      String provider,
      String status,
      boolean dryRun,
      int batchLimit,
      int attemptNumber,
      Long retryOfExecutionId,
      Instant startedAt,
      Instant completedAt,
      int statisticsCandidates,
      int statisticsSynchronized,
      int statisticsFailed,
      int analyticsCandidates,
      int analyticsReady,
      int analyticsInsufficient,
      int analyticsFailed,
      String resultPayload,
      String lastError) {
    static ExecutionResponse from(SeasonDataQualityExecution row) {
      return new ExecutionResponse(
          row.getId(),
          row.getExecutionGroupId(),
          row.getSeasonId(),
          row.getProvider().name(),
          row.getStatus().name(),
          row.isDryRun(),
          row.getBatchLimit(),
          row.getAttemptNumber(),
          row.getRetryOfExecutionId(),
          row.getStartedAt(),
          row.getCompletedAt(),
          row.getStatisticsCandidates(),
          row.getStatisticsSynchronized(),
          row.getStatisticsFailed(),
          row.getAnalyticsCandidates(),
          row.getAnalyticsReady(),
          row.getAnalyticsInsufficient(),
          row.getAnalyticsFailed(),
          row.getResultPayload(),
          row.getLastError());
    }
  }
}
