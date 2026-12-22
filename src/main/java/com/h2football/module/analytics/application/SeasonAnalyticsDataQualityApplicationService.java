package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SeasonAnalyticsDataQualityApplicationService {
  private static final int MAX_ISSUE_DETAILS = 50;

  private final SeasonMatchStatisticsCoverageApplicationService statisticsCoverage;
  private final MatchRepository matches;
  private final MatchAnalyticsRepository analytics;
  private final Clock clock;

  public SeasonAnalyticsDataQualityApplicationService(
      SeasonMatchStatisticsCoverageApplicationService statisticsCoverage,
      MatchRepository matches,
      MatchAnalyticsRepository analytics,
      Clock clock) {
    this.statisticsCoverage = statisticsCoverage;
    this.matches = matches;
    this.analytics = analytics;
    this.clock = clock;
  }

  public SeasonAnalyticsDataQualityReport assess(Long seasonId, Provider provider) {
    SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage statistics =
        statisticsCoverage.assess(seasonId, provider);
    List<Match> seasonMatches = matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId);
    List<MatchAnalytics> seasonAnalytics =
        analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(seasonId, provider);

    Set<Long> analyticsMatchIds = new HashSet<>();
    int readyAnalytics = 0;
    int insufficientAnalytics = 0;
    for (MatchAnalytics item : seasonAnalytics) {
      analyticsMatchIds.add(item.getMatch().getId());
      if (item.getStatus() == MatchAnalyticsStatus.READY) {
        readyAnalytics++;
      } else if (item.getStatus() == MatchAnalyticsStatus.INSUFFICIENT_DATA) {
        insufficientAnalytics++;
      }
    }

    int finishedMatchesMissingScores = 0;
    int matchesWithoutAnalytics = 0;
    int finishedMatches = 0;
    List<DataQualityIssue> issueDetails = new ArrayList<>();

    for (Match match : seasonMatches) {
      boolean finished = match.getStatus() == MatchStatus.FINISHED;
      if (finished) {
        finishedMatches++;
        if (match.getHomeScore() == null || match.getAwayScore() == null) {
          finishedMatchesMissingScores++;
          addIssue(
              issueDetails,
              new DataQualityIssue(
                  "FINISHED_MATCH_MISSING_SCORE",
                  "HIGH",
                  match.getId(),
                  match.getHomeTeam().getName(),
                  match.getAwayTeam().getName(),
                  "Finished match is missing one or both final scores"));
        }
      }
      if (!analyticsMatchIds.contains(match.getId())) {
        matchesWithoutAnalytics++;
        addIssue(
            issueDetails,
            new DataQualityIssue(
                "MATCH_ANALYTICS_NOT_GENERATED",
                "MEDIUM",
                match.getId(),
                match.getHomeTeam().getName(),
                match.getAwayTeam().getName(),
                "No analytics snapshot exists for this match and provider"));
      }
    }

    for (var incomplete : statistics.incompleteMatches()) {
      String missing =
          incomplete.missingHomeExpectedGoals() && incomplete.missingAwayExpectedGoals()
              ? "home and away expected-goals observations"
              : incomplete.missingHomeExpectedGoals()
                  ? "home expected-goals observation"
                  : "away expected-goals observation";
      addIssue(
          issueDetails,
          new DataQualityIssue(
              "EXPECTED_GOALS_INCOMPLETE",
              "HIGH",
              incomplete.matchId(),
              incomplete.homeTeam(),
              incomplete.awayTeam(),
              "Missing " + missing));
    }

    int totalIssueCount =
        finishedMatchesMissingScores
            + matchesWithoutAnalytics
            + statistics.incompleteMatches().size();
    int eligible = statistics.eligibleFinishedMatches();
    BigDecimal analyticsCoverage = percentage(seasonAnalytics.size(), seasonMatches.size());
    BigDecimal readyAnalyticsRate = percentage(readyAnalytics, seasonAnalytics.size());
    BigDecimal scoreCompleteness =
        percentage(finishedMatches - finishedMatchesMissingScores, finishedMatches);

    List<String> blockers = new ArrayList<>();
    if (seasonMatches.isEmpty()) blockers.add("Season has no synchronized matches");
    if (eligible == 0)
      blockers.add(
          "No finished matches with complete scores are available for historical statistics");
    if (finishedMatchesMissingScores > 0) blockers.add("Finished matches are missing final scores");
    if (statistics.matchesMissingExpectedGoals() > 0)
      blockers.add("Expected-goals observations are incomplete");
    if (matchesWithoutAnalytics > 0) blockers.add("Some matches do not have analytics snapshots");
    if (insufficientAnalytics > 0)
      blockers.add("Some analytics snapshots are marked INSUFFICIENT_DATA");

    DataQualityStatus status =
        blockers.isEmpty()
            ? DataQualityStatus.COMPLETE
            : eligible == 0
                ? DataQualityStatus.INSUFFICIENT_DATA
                : DataQualityStatus.NEEDS_ATTENTION;

    return new SeasonAnalyticsDataQualityReport(
        seasonId,
        provider,
        status,
        seasonMatches.size(),
        finishedMatches,
        finishedMatchesMissingScores,
        scoreCompleteness,
        statistics.eligibleFinishedMatches(),
        statistics.matchesWithExpectedGoalsForBothTeams(),
        statistics.matchesMissingExpectedGoals(),
        statistics.expectedGoalsCoveragePercentage(),
        seasonAnalytics.size(),
        readyAnalytics,
        insufficientAnalytics,
        matchesWithoutAnalytics,
        analyticsCoverage,
        readyAnalyticsRate,
        List.copyOf(blockers),
        List.copyOf(issueDetails),
        totalIssueCount,
        issueDetails.size(),
        totalIssueCount > issueDetails.size(),
        Instant.now(clock));
  }

  private void addIssue(List<DataQualityIssue> issues, DataQualityIssue issue) {
    if (issues.size() < MAX_ISSUE_DETAILS) issues.add(issue);
  }

  private BigDecimal percentage(int numerator, int denominator) {
    if (denominator == 0) return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    return BigDecimal.valueOf(numerator)
        .multiply(BigDecimal.valueOf(100))
        .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
  }

  public enum DataQualityStatus {
    COMPLETE,
    NEEDS_ATTENTION,
    INSUFFICIENT_DATA
  }

  public record SeasonAnalyticsDataQualityReport(
      Long seasonId,
      Provider provider,
      DataQualityStatus status,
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
      List<String> blockers,
      List<DataQualityIssue> issues,
      int totalIssueCount,
      int returnedIssueCount,
      boolean issueDetailsTruncated,
      Instant assessedAt) {}

  public record DataQualityIssue(
      String code,
      String severity,
      Long matchId,
      String homeTeam,
      String awayTeam,
      String description) {}
}
