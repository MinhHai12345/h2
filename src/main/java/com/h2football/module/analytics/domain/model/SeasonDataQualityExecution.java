package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(
    name = "season_data_quality_executions",
    indexes = {
      @Index(
          name = "idx_data_quality_execution_group",
          columnList = "execution_group_id, created_at"),
      @Index(name = "idx_data_quality_execution_season", columnList = "season_id, created_at"),
      @Index(name = "idx_data_quality_execution_status", columnList = "status, created_at"),
      @Index(name = "idx_data_quality_execution_retry", columnList = "retry_of_execution_id")
    })
public class SeasonDataQualityExecution extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "execution_group_id", nullable = false, length = 36)
  private String executionGroupId;

  @Column(name = "season_id", nullable = false)
  private Long seasonId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private Provider provider;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 24)
  private SeasonDataQualityExecutionStatus status;

  @Column(name = "dry_run", nullable = false)
  private boolean dryRun;

  @Column(name = "batch_limit", nullable = false)
  private int batchLimit;

  @Column(name = "attempt_number", nullable = false)
  private int attemptNumber;

  @Column(name = "retry_of_execution_id")
  private Long retryOfExecutionId;

  @Column(name = "started_at", nullable = false)
  private Instant startedAt;

  @Column(name = "completed_at")
  private Instant completedAt;

  @Column(name = "statistics_candidates", nullable = false)
  private int statisticsCandidates;

  @Column(name = "statistics_synchronized", nullable = false)
  private int statisticsSynchronized;

  @Column(name = "statistics_failed", nullable = false)
  private int statisticsFailed;

  @Column(name = "analytics_candidates", nullable = false)
  private int analyticsCandidates;

  @Column(name = "analytics_ready", nullable = false)
  private int analyticsReady;

  @Column(name = "analytics_insufficient", nullable = false)
  private int analyticsInsufficient;

  @Column(name = "analytics_failed", nullable = false)
  private int analyticsFailed;

  @Column(name = "result_payload", columnDefinition = "JSON")
  private String resultPayload;

  @Column(name = "last_error", length = 2000)
  private String lastError;

  protected SeasonDataQualityExecution() {}

  public SeasonDataQualityExecution(
      String executionGroupId,
      Long seasonId,
      Provider provider,
      boolean dryRun,
      int batchLimit,
      int attemptNumber,
      Long retryOfExecutionId,
      Instant startedAt) {
    if (executionGroupId == null
        || executionGroupId.isBlank()
        || seasonId == null
        || seasonId <= 0
        || provider == null
        || batchLimit < 1
        || batchLimit > 500
        || attemptNumber < 1
        || startedAt == null) {
      throw new IllegalArgumentException(
          "Valid execution identity, season, provider and timestamps are required");
    }
    this.executionGroupId = executionGroupId;
    this.seasonId = seasonId;
    this.provider = provider;
    this.dryRun = dryRun;
    this.batchLimit = batchLimit;
    this.attemptNumber = attemptNumber;
    this.retryOfExecutionId = retryOfExecutionId;
    this.startedAt = startedAt;
    this.status = SeasonDataQualityExecutionStatus.RUNNING;
  }

  public void complete(
      SeasonDataQualityExecutionStatus finalStatus,
      int statisticsCandidates,
      int statisticsSynchronized,
      int statisticsFailed,
      int analyticsCandidates,
      int analyticsReady,
      int analyticsInsufficient,
      int analyticsFailed,
      String resultPayload,
      Instant completedAt) {
    if (finalStatus != SeasonDataQualityExecutionStatus.COMPLETED
        && finalStatus != SeasonDataQualityExecutionStatus.PARTIAL_FAILURE) {
      throw new IllegalArgumentException("Invalid completed execution status");
    }
    this.status = finalStatus;
    this.statisticsCandidates = statisticsCandidates;
    this.statisticsSynchronized = statisticsSynchronized;
    this.statisticsFailed = statisticsFailed;
    this.analyticsCandidates = analyticsCandidates;
    this.analyticsReady = analyticsReady;
    this.analyticsInsufficient = analyticsInsufficient;
    this.analyticsFailed = analyticsFailed;
    this.resultPayload = resultPayload;
    this.completedAt = completedAt;
    this.lastError = null;
  }

  public void fail(String message, Instant completedAt) {
    this.status = SeasonDataQualityExecutionStatus.FAILED;
    this.lastError =
        message == null
            ? "Execution failed"
            : message.substring(0, Math.min(2000, message.length()));
    this.completedAt = completedAt;
  }

  public Long getId() {
    return id;
  }

  public String getExecutionGroupId() {
    return executionGroupId;
  }

  public Long getSeasonId() {
    return seasonId;
  }

  public Provider getProvider() {
    return provider;
  }

  public SeasonDataQualityExecutionStatus getStatus() {
    return status;
  }

  public boolean isDryRun() {
    return dryRun;
  }

  public int getBatchLimit() {
    return batchLimit;
  }

  public int getAttemptNumber() {
    return attemptNumber;
  }

  public Long getRetryOfExecutionId() {
    return retryOfExecutionId;
  }

  public Instant getStartedAt() {
    return startedAt;
  }

  public Instant getCompletedAt() {
    return completedAt;
  }

  public int getStatisticsCandidates() {
    return statisticsCandidates;
  }

  public int getStatisticsSynchronized() {
    return statisticsSynchronized;
  }

  public int getStatisticsFailed() {
    return statisticsFailed;
  }

  public int getAnalyticsCandidates() {
    return analyticsCandidates;
  }

  public int getAnalyticsReady() {
    return analyticsReady;
  }

  public int getAnalyticsInsufficient() {
    return analyticsInsufficient;
  }

  public int getAnalyticsFailed() {
    return analyticsFailed;
  }

  public String getResultPayload() {
    return resultPayload;
  }

  public String getLastError() {
    return lastError;
  }
}
