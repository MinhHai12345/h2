package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.ingestion.application.SeasonHistoricalMatchStatisticsBackfillApplicationService;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Coordinates existing statistics backfill and analytics rebuild use cases. Preview mode is
 * non-mutating; execution only rebuilds future matches without READY analytics.
 */
@Service
public class SeasonAnalyticsDataQualityRemediationApplicationService {
  private final SeasonMatchStatisticsCoverageApplicationService statisticsCoverage;
  private final SeasonHistoricalMatchStatisticsBackfillApplicationService statisticsBackfill;
  private final MatchRepository matches;
  private final MatchAnalyticsRepository analytics;
  private final MatchAnalyticsApplicationService matchAnalytics;
  private final Clock clock;

  public SeasonAnalyticsDataQualityRemediationApplicationService(
      SeasonMatchStatisticsCoverageApplicationService statisticsCoverage,
      SeasonHistoricalMatchStatisticsBackfillApplicationService statisticsBackfill,
      MatchRepository matches,
      MatchAnalyticsRepository analytics,
      MatchAnalyticsApplicationService matchAnalytics,
      Clock clock) {
    this.statisticsCoverage = statisticsCoverage;
    this.statisticsBackfill = statisticsBackfill;
    this.matches = matches;
    this.analytics = analytics;
    this.matchAnalytics = matchAnalytics;
    this.clock = clock;
  }

  public RemediationResult remediate(Long seasonId, Provider provider, int limit, boolean dryRun) {
    validate(seasonId, provider, limit);

    var coverageBefore = statisticsCoverage.assess(seasonId, provider);
    var initialAnalyticsCandidates = findAnalyticsCandidates(seasonId, limit);
    var backfillResult = statisticsBackfill.backfill(seasonId, provider, limit, dryRun);

    List<AnalyticsRemediationResult> analyticsResults = new ArrayList<>();
    if (!dryRun) {
      for (AnalyticsCandidate candidate : findAnalyticsCandidates(seasonId, limit)) {
        try {
          MatchAnalytics rebuilt = matchAnalytics.rebuild(candidate.matchId(), provider);
          analyticsResults.add(
              new AnalyticsRemediationResult(
                  candidate.matchId(), rebuilt.getStatus().name(), rebuilt.getComputedAt(), null));
        } catch (RuntimeException exception) {
          analyticsResults.add(
              new AnalyticsRemediationResult(
                  candidate.matchId(), "FAILED", null, safeMessage(exception)));
        }
      }
    }

    var coverageAfter = dryRun ? coverageBefore : statisticsCoverage.assess(seasonId, provider);
    int finishedMatchesMissingScores =
        (int)
            matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId).stream()
                .filter(match -> match.getStatus() == MatchStatus.FINISHED)
                .filter(match -> match.getHomeScore() == null || match.getAwayScore() == null)
                .count();

    return new RemediationResult(
        seasonId,
        provider,
        dryRun,
        Instant.now(clock),
        coverageBefore.matchesMissingExpectedGoals(),
        backfillResult.candidatesSelected(),
        backfillResult.matchesSynchronized(),
        backfillResult.failedMatches(),
        backfillResult.missingProviderMappings(),
        coverageAfter.matchesMissingExpectedGoals(),
        initialAnalyticsCandidates.size(),
        dryRun ? 0 : analyticsResults.size(),
        (int) analyticsResults.stream().filter(item -> "READY".equals(item.status())).count(),
        (int)
            analyticsResults.stream()
                .filter(item -> "INSUFFICIENT_DATA".equals(item.status()))
                .count(),
        (int) analyticsResults.stream().filter(item -> "FAILED".equals(item.status())).count(),
        finishedMatchesMissingScores,
        List.copyOf(initialAnalyticsCandidates),
        List.copyOf(analyticsResults));
  }

  private List<AnalyticsCandidate> findAnalyticsCandidates(Long seasonId, int limit) {
    Instant now = Instant.now(clock);
    Map<Long, MatchAnalytics> existing = new HashMap<>();
    analytics
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(seasonId, Provider.SOFASCORE)
        .forEach(item -> existing.put(item.getMatch().getId(), item));

    return matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId).stream()
        .filter(match -> match.getStatus() == MatchStatus.NOT_STARTED)
        .filter(match -> match.getKickoffAt() != null && match.getKickoffAt().isAfter(now))
        .filter(
            match -> {
              MatchAnalytics snapshot = existing.get(match.getId());
              return snapshot == null || snapshot.getStatus() != MatchAnalyticsStatus.READY;
            })
        .limit(limit)
        .map(
            match -> {
              MatchAnalytics snapshot = existing.get(match.getId());
              String reason =
                  snapshot == null
                      ? "MISSING_ANALYTICS"
                      : "ANALYTICS_" + snapshot.getStatus().name();
              return new AnalyticsCandidate(
                  match.getId(),
                  match.getHomeTeam().getName(),
                  match.getAwayTeam().getName(),
                  match.getKickoffAt(),
                  reason);
            })
        .toList();
  }

  private void validate(Long seasonId, Provider provider, int limit) {
    if (seasonId == null || seasonId <= 0 || provider != Provider.SOFASCORE) {
      throw new IllegalArgumentException("Positive seasonId and SOFASCORE provider are required");
    }
    if (limit < 1 || limit > 500) {
      throw new IllegalArgumentException("limit must be between 1 and 500");
    }
  }

  private String safeMessage(RuntimeException exception) {
    return exception.getMessage() == null
        ? exception.getClass().getSimpleName()
        : exception.getMessage();
  }

  public record RemediationResult(
      Long seasonId,
      Provider provider,
      boolean dryRun,
      Instant requestedAt,
      int missingExpectedGoalsBefore,
      int statisticsCandidatesSelected,
      int statisticsMatchesSynchronized,
      int statisticsFailedMatches,
      int missingProviderMappings,
      int missingExpectedGoalsAfter,
      int analyticsCandidatesFound,
      int analyticsMatchesAttempted,
      int analyticsReady,
      int analyticsInsufficientData,
      int analyticsFailed,
      int finishedMatchesMissingScores,
      List<AnalyticsCandidate> analyticsCandidates,
      List<AnalyticsRemediationResult> analyticsResults) {}

  public record AnalyticsCandidate(
      Long matchId, String homeTeam, String awayTeam, Instant kickoffAt, String reason) {}

  public record AnalyticsRemediationResult(
      Long matchId, String status, Instant computedAt, String error) {}
}
