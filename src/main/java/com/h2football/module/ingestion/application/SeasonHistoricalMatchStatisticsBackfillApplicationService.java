package com.h2football.module.ingestion.application;

import com.h2football.module.analytics.application.SeasonMatchStatisticsCoverageApplicationService;
import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/** Backfills missing SofaScore match statistics for finished matches in one canonical season. */
@Service
public class SeasonHistoricalMatchStatisticsBackfillApplicationService {
  private static final Provider SUPPORTED_PROVIDER = Provider.SOFASCORE;
  private static final int MAX_BATCH_SIZE = 500;

  private final SeasonMatchStatisticsCoverageApplicationService coverage;
  private final ExternalIdentityService identities;
  private final SofaScoreMatchStatisticsIngestionService statistics;

  public SeasonHistoricalMatchStatisticsBackfillApplicationService(
      SeasonMatchStatisticsCoverageApplicationService coverage,
      ExternalIdentityService identities,
      SofaScoreMatchStatisticsIngestionService statistics) {
    this.coverage = coverage;
    this.identities = identities;
    this.statistics = statistics;
  }

  public BackfillResult backfill(Long seasonId, Provider provider, int limit, boolean dryRun) {
    if (seasonId == null || seasonId <= 0) {
      throw new IllegalArgumentException("Positive seasonId is required");
    }
    if (provider != SUPPORTED_PROVIDER) {
      throw new IllegalArgumentException(
          "Historical statistics backfill currently supports SOFASCORE only");
    }
    if (limit < 1 || limit > MAX_BATCH_SIZE) {
      throw new IllegalArgumentException("limit must be between 1 and " + MAX_BATCH_SIZE);
    }

    var before = coverage.assess(seasonId, provider);
    List<SeasonMatchStatisticsCoverageApplicationService.MatchStatisticsCoverage> candidates =
        before.incompleteMatches().stream().limit(limit).toList();

    int synchronizedMatches = 0;
    int failedMatches = 0;
    int missingProviderMappings = 0;
    List<BackfillMatchResult> results = new ArrayList<>();

    for (var candidate : candidates) {
      Long matchId = candidate.matchId();
      try {
        String externalId =
            identities.findExternalId(ResourceType.MATCH, SUPPORTED_PROVIDER, matchId).orElse(null);
        if (externalId == null) {
          missingProviderMappings++;
          results.add(
              new BackfillMatchResult(
                  matchId,
                  candidate.homeTeam(),
                  candidate.awayTeam(),
                  "MISSING_PROVIDER_IDENTITY",
                  null,
                  0,
                  0,
                  "No active SofaScore event identity is mapped to this match"));
          continue;
        }

        long eventId = parseEventId(externalId, matchId);
        if (dryRun) {
          results.add(
              new BackfillMatchResult(
                  matchId,
                  candidate.homeTeam(),
                  candidate.awayTeam(),
                  "READY_TO_SYNC",
                  eventId,
                  0,
                  0,
                  null));
          continue;
        }

        var sync = statistics.sync(eventId);
        synchronizedMatches++;
        results.add(
            new BackfillMatchResult(
                matchId,
                candidate.homeTeam(),
                candidate.awayTeam(),
                sync.discoveredStatistics() == 0 ? "NO_PROVIDER_STATISTICS" : "SYNCHRONIZED",
                eventId,
                sync.discoveredStatistics(),
                sync.storedStatistics(),
                null));
      } catch (RuntimeException exception) {
        failedMatches++;
        results.add(
            new BackfillMatchResult(
                matchId,
                candidate.homeTeam(),
                candidate.awayTeam(),
                "FAILED",
                null,
                0,
                0,
                safeMessage(exception)));
      }
    }

    var after = dryRun ? before : coverage.assess(seasonId, provider);
    return new BackfillResult(
        seasonId,
        provider,
        dryRun,
        before.matchesMissingExpectedGoals(),
        candidates.size(),
        synchronizedMatches,
        failedMatches,
        missingProviderMappings,
        after.matchesMissingExpectedGoals(),
        before,
        after,
        List.copyOf(results));
  }

  private long parseEventId(String externalId, Long matchId) {
    try {
      long eventId = Long.parseLong(externalId);
      if (eventId <= 0) {
        throw new NumberFormatException("ID must be positive");
      }
      return eventId;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException(
          "Invalid SofaScore event identity for canonical match " + matchId, exception);
    }
  }

  private String safeMessage(RuntimeException exception) {
    return exception.getMessage() == null
        ? exception.getClass().getSimpleName()
        : exception.getMessage();
  }

  public record BackfillResult(
      Long seasonId,
      Provider provider,
      boolean dryRun,
      int matchesMissingExpectedGoalsBefore,
      int candidatesSelected,
      int matchesSynchronized,
      int failedMatches,
      int missingProviderMappings,
      int remainingMatchesMissingExpectedGoals,
      SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage coverageBefore,
      SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage coverageAfter,
      List<BackfillMatchResult> matches) {}

  public record BackfillMatchResult(
      Long matchId,
      String homeTeam,
      String awayTeam,
      String status,
      Long sofaScoreEventId,
      int discoveredStatistics,
      int storedStatistics,
      String message) {}
}
