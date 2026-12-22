package com.h2football.module.analytics.application;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.SeasonAnalyticsDataQualityReport;
import com.h2football.module.analytics.domain.model.SeasonDataQualitySnapshot;
import com.h2football.module.analytics.domain.repository.SeasonDataQualitySnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeasonDataQualitySnapshotApplicationService {
  private static final int MAX_DAYS = 365;
  private static final int MAX_SNAPSHOTS = 365;

  private final SeasonAnalyticsDataQualityApplicationService dataQuality;
  private final SeasonDataQualitySnapshotRepository snapshots;
  private final Clock clock;

  public SeasonDataQualitySnapshotApplicationService(
      SeasonAnalyticsDataQualityApplicationService dataQuality,
      SeasonDataQualitySnapshotRepository snapshots,
      Clock clock) {
    this.dataQuality = dataQuality;
    this.snapshots = snapshots;
    this.clock = clock;
  }

  @Transactional
  public SnapshotResponse capture(Long executionId, Long seasonId, Provider provider) {
    if (executionId == null
        || executionId <= 0
        || seasonId == null
        || seasonId <= 0
        || provider == null) {
      throw new IllegalArgumentException("Execution, season and provider are required");
    }
    var existing = snapshots.findByExecutionId(executionId);
    if (existing.isPresent()) return SnapshotResponse.from(existing.get());

    SeasonAnalyticsDataQualityReport report = dataQuality.assess(seasonId, provider);
    SeasonDataQualitySnapshot snapshot =
        new SeasonDataQualitySnapshot(
            executionId,
            seasonId,
            provider,
            Instant.now(clock),
            report.status().name(),
            report.totalMatches(),
            report.finishedMatches(),
            report.finishedMatchesMissingScores(),
            report.scoreCompletenessPercentage(),
            report.eligibleFinishedMatches(),
            report.matchesWithExpectedGoalsForBothTeams(),
            report.matchesMissingExpectedGoals(),
            report.expectedGoalsCoveragePercentage(),
            report.matchesWithAnalytics(),
            report.readyAnalytics(),
            report.insufficientAnalytics(),
            report.matchesWithoutAnalytics(),
            report.analyticsCoveragePercentage(),
            report.readyAnalyticsPercentage(),
            report.totalIssueCount());
    return SnapshotResponse.from(snapshots.save(snapshot));
  }

  @Transactional(readOnly = true)
  public HistoryReport getHistory(Long seasonId, Provider provider, int days) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }
    if (days < 1 || days > MAX_DAYS) {
      throw new IllegalArgumentException("days must be between 1 and " + MAX_DAYS);
    }
    Instant to = Instant.now(clock);
    Instant from = to.minus(days, ChronoUnit.DAYS);
    List<SeasonDataQualitySnapshot> fetched =
        snapshots
            .findTop366BySeasonIdAndProviderAndCapturedAtGreaterThanEqualAndCapturedAtLessThanEqualOrderByCapturedAtDesc(
                seasonId, provider, from, to);
    boolean truncated = fetched.size() > MAX_SNAPSHOTS;
    List<SeasonDataQualitySnapshot> rows =
        new ArrayList<>(truncated ? fetched.subList(0, MAX_SNAPSHOTS) : fetched);
    rows.sort(Comparator.comparing(SeasonDataQualitySnapshot::getCapturedAt));
    List<SnapshotResponse> history = rows.stream().map(SnapshotResponse::from).toList();
    SnapshotResponse first = history.isEmpty() ? null : history.get(0);
    SnapshotResponse latest = history.isEmpty() ? null : history.get(history.size() - 1);
    CoverageChange change =
        first == null || latest == null
            ? null
            : new CoverageChange(
                latest.scoreCompletenessPercentage().subtract(first.scoreCompletenessPercentage()),
                latest
                    .expectedGoalsCoveragePercentage()
                    .subtract(first.expectedGoalsCoveragePercentage()),
                latest.analyticsCoveragePercentage().subtract(first.analyticsCoveragePercentage()),
                latest.readyAnalyticsPercentage().subtract(first.readyAnalyticsPercentage()),
                latest.totalIssueCount() - first.totalIssueCount());
    return new HistoryReport(
        seasonId,
        provider,
        days,
        from,
        to,
        history.size(),
        MAX_SNAPSHOTS,
        truncated,
        first,
        latest,
        change,
        history,
        Instant.now(clock));
  }

  public record SnapshotResponse(
      Long id,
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
    static SnapshotResponse from(SeasonDataQualitySnapshot row) {
      return new SnapshotResponse(
          row.getId(),
          row.getExecutionId(),
          row.getSeasonId(),
          row.getProvider(),
          row.getCapturedAt(),
          row.getStatus(),
          row.getTotalMatches(),
          row.getFinishedMatches(),
          row.getFinishedMatchesMissingScores(),
          row.getScoreCompletenessPercentage(),
          row.getEligibleFinishedMatches(),
          row.getMatchesWithExpectedGoalsForBothTeams(),
          row.getMatchesMissingExpectedGoals(),
          row.getExpectedGoalsCoveragePercentage(),
          row.getMatchesWithAnalytics(),
          row.getReadyAnalytics(),
          row.getInsufficientAnalytics(),
          row.getMatchesWithoutAnalytics(),
          row.getAnalyticsCoveragePercentage(),
          row.getReadyAnalyticsPercentage(),
          row.getTotalIssueCount());
    }
  }

  public record CoverageChange(
      BigDecimal scoreCompletenessPercentagePoints,
      BigDecimal expectedGoalsCoveragePercentagePoints,
      BigDecimal analyticsCoveragePercentagePoints,
      BigDecimal readyAnalyticsPercentagePoints,
      int issueCountChange) {}

  public record HistoryReport(
      Long seasonId,
      Provider provider,
      int requestedDays,
      Instant from,
      Instant to,
      int sampledSnapshots,
      int sampleLimit,
      boolean truncated,
      SnapshotResponse firstSnapshot,
      SnapshotResponse latestSnapshot,
      CoverageChange changeSinceFirstSnapshot,
      List<SnapshotResponse> snapshots,
      Instant generatedAt) {}
}
