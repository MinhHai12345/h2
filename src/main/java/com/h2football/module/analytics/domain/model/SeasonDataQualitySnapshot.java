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
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(
    name = "season_data_quality_snapshots",
    uniqueConstraints = {
      @UniqueConstraint(name = "uk_data_quality_snapshot_execution", columnNames = "execution_id")
    },
    indexes = {
      @Index(
          name = "idx_data_quality_snapshot_season_time",
          columnList = "season_id, provider, captured_at")
    })
public class SeasonDataQualitySnapshot extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "execution_id", nullable = false)
  private Long executionId;

  @Column(name = "season_id", nullable = false)
  private Long seasonId;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 30)
  private Provider provider;

  @Column(name = "captured_at", nullable = false)
  private Instant capturedAt;

  @Column(nullable = false, length = 30)
  private String status;

  @Column(name = "total_matches", nullable = false)
  private int totalMatches;

  @Column(name = "finished_matches", nullable = false)
  private int finishedMatches;

  @Column(name = "finished_matches_missing_scores", nullable = false)
  private int finishedMatchesMissingScores;

  @Column(name = "score_completeness_percentage", nullable = false, precision = 7, scale = 2)
  private BigDecimal scoreCompletenessPercentage;

  @Column(name = "eligible_finished_matches", nullable = false)
  private int eligibleFinishedMatches;

  @Column(name = "matches_with_expected_goals_for_both_teams", nullable = false)
  private int matchesWithExpectedGoalsForBothTeams;

  @Column(name = "matches_missing_expected_goals", nullable = false)
  private int matchesMissingExpectedGoals;

  @Column(name = "expected_goals_coverage_percentage", nullable = false, precision = 7, scale = 2)
  private BigDecimal expectedGoalsCoveragePercentage;

  @Column(name = "matches_with_analytics", nullable = false)
  private int matchesWithAnalytics;

  @Column(name = "ready_analytics", nullable = false)
  private int readyAnalytics;

  @Column(name = "insufficient_analytics", nullable = false)
  private int insufficientAnalytics;

  @Column(name = "matches_without_analytics", nullable = false)
  private int matchesWithoutAnalytics;

  @Column(name = "analytics_coverage_percentage", nullable = false, precision = 7, scale = 2)
  private BigDecimal analyticsCoveragePercentage;

  @Column(name = "ready_analytics_percentage", nullable = false, precision = 7, scale = 2)
  private BigDecimal readyAnalyticsPercentage;

  @Column(name = "total_issue_count", nullable = false)
  private int totalIssueCount;

  protected SeasonDataQualitySnapshot() {}

  public SeasonDataQualitySnapshot(
      Long executionId,
      Long seasonId,
      Provider provider,
      Instant capturedAt,
      String status,
      int totalMatches,
      int finishedMatches,
      int finishedMatchesMissingScores,
      BigDecimal scoreCompletenessPercentage,
      int eligibleFinishedMatches,
      int matchesWithExpectedGoalsForBothTeams,
      int matchesMissingExpectedGoals,
      BigDecimal expectedGoalsCoveragePercentage,
      int matchesWithAnalytics,
      int readyAnalytics,
      int insufficientAnalytics,
      int matchesWithoutAnalytics,
      BigDecimal analyticsCoveragePercentage,
      BigDecimal readyAnalyticsPercentage,
      int totalIssueCount) {
    if (executionId == null
        || executionId <= 0
        || seasonId == null
        || seasonId <= 0
        || provider == null
        || capturedAt == null
        || status == null
        || status.isBlank()) {
      throw new IllegalArgumentException(
          "Snapshot execution, season, provider and timestamp are required");
    }
    if (totalMatches < 0
        || finishedMatches < 0
        || finishedMatchesMissingScores < 0
        || eligibleFinishedMatches < 0
        || matchesWithExpectedGoalsForBothTeams < 0
        || matchesMissingExpectedGoals < 0
        || matchesWithAnalytics < 0
        || readyAnalytics < 0
        || insufficientAnalytics < 0
        || matchesWithoutAnalytics < 0
        || totalIssueCount < 0) {
      throw new IllegalArgumentException("Snapshot counters must not be negative");
    }
    this.executionId = executionId;
    this.seasonId = seasonId;
    this.provider = provider;
    this.capturedAt = capturedAt;
    this.status = status;
    this.totalMatches = totalMatches;
    this.finishedMatches = finishedMatches;
    this.finishedMatchesMissingScores = finishedMatchesMissingScores;
    this.scoreCompletenessPercentage = scoreCompletenessPercentage;
    this.eligibleFinishedMatches = eligibleFinishedMatches;
    this.matchesWithExpectedGoalsForBothTeams = matchesWithExpectedGoalsForBothTeams;
    this.matchesMissingExpectedGoals = matchesMissingExpectedGoals;
    this.expectedGoalsCoveragePercentage = expectedGoalsCoveragePercentage;
    this.matchesWithAnalytics = matchesWithAnalytics;
    this.readyAnalytics = readyAnalytics;
    this.insufficientAnalytics = insufficientAnalytics;
    this.matchesWithoutAnalytics = matchesWithoutAnalytics;
    this.analyticsCoveragePercentage = analyticsCoveragePercentage;
    this.readyAnalyticsPercentage = readyAnalyticsPercentage;
    this.totalIssueCount = totalIssueCount;
  }

  public Long getId() {
    return id;
  }

  public Long getExecutionId() {
    return executionId;
  }

  public Long getSeasonId() {
    return seasonId;
  }

  public Provider getProvider() {
    return provider;
  }

  public Instant getCapturedAt() {
    return capturedAt;
  }

  public String getStatus() {
    return status;
  }

  public int getTotalMatches() {
    return totalMatches;
  }

  public int getFinishedMatches() {
    return finishedMatches;
  }

  public int getFinishedMatchesMissingScores() {
    return finishedMatchesMissingScores;
  }

  public BigDecimal getScoreCompletenessPercentage() {
    return scoreCompletenessPercentage;
  }

  public int getEligibleFinishedMatches() {
    return eligibleFinishedMatches;
  }

  public int getMatchesWithExpectedGoalsForBothTeams() {
    return matchesWithExpectedGoalsForBothTeams;
  }

  public int getMatchesMissingExpectedGoals() {
    return matchesMissingExpectedGoals;
  }

  public BigDecimal getExpectedGoalsCoveragePercentage() {
    return expectedGoalsCoveragePercentage;
  }

  public int getMatchesWithAnalytics() {
    return matchesWithAnalytics;
  }

  public int getReadyAnalytics() {
    return readyAnalytics;
  }

  public int getInsufficientAnalytics() {
    return insufficientAnalytics;
  }

  public int getMatchesWithoutAnalytics() {
    return matchesWithoutAnalytics;
  }

  public BigDecimal getAnalyticsCoveragePercentage() {
    return analyticsCoveragePercentage;
  }

  public BigDecimal getReadyAnalyticsPercentage() {
    return readyAnalyticsPercentage;
  }

  public int getTotalIssueCount() {
    return totalIssueCount;
  }
}
