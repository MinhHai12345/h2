package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Rebuilds pre-match analytics for future fixtures in one canonical season.
 *
 * <p>This use case is deliberately separate from match ingestion: syncing fixtures remains
 * responsible only for canonical match data, while analytics can be refreshed independently
 * after match statistics have been ingested.
 */
@Service
@Transactional
public class SeasonMatchAnalyticsRefreshApplicationService {
  private final MatchRepository matches;
  private final MatchAnalyticsApplicationService matchAnalytics;
  private final Clock clock;

  public SeasonMatchAnalyticsRefreshApplicationService(
      MatchRepository matches, MatchAnalyticsApplicationService matchAnalytics, Clock clock) {
    this.matches = matches;
    this.matchAnalytics = matchAnalytics;
    this.clock = clock;
  }

  public SeasonRefreshResult rebuildUpcoming(Long seasonId, Provider provider) {
    if (seasonId == null || seasonId <= 0 || provider == null) {
      throw new IllegalArgumentException("Positive seasonId and provider are required");
    }

    Instant now = Instant.now(clock);
    List<Match> upcoming =
        matches.findAllBySeasonIdOrderByKickoffAtAsc(seasonId).stream()
            .filter(match -> match.getStatus() == MatchStatus.NOT_STARTED)
            .filter(match -> match.getKickoffAt() != null && match.getKickoffAt().isAfter(now))
            .toList();

    List<MatchRefreshResult> results = new ArrayList<>();
    int ready = 0;
    int insufficient = 0;
    int failed = 0;

    for (Match match : upcoming) {
      try {
        MatchAnalytics analytics = matchAnalytics.rebuild(match.getId(), provider);
        if (analytics.getStatus() == MatchAnalyticsStatus.READY) {
          ready++;
        } else {
          insufficient++;
        }
        results.add(
            new MatchRefreshResult(
                match.getId(),
                analytics.getStatus().name(),
                analytics.getComputedAt(),
                analytics.getInsufficientDataReason(),
                null));
      } catch (RuntimeException exception) {
        failed++;
        String message =
            exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        results.add(
            new MatchRefreshResult(match.getId(), "FAILED", null, null, message));
      }
    }

    return new SeasonRefreshResult(
        seasonId,
        provider,
        now,
        upcoming.size(),
        ready,
        insufficient,
        failed,
        List.copyOf(results));
  }

  public record SeasonRefreshResult(
      Long seasonId,
      Provider provider,
      Instant requestedAt,
      int attemptedMatches,
      int readyMatches,
      int insufficientDataMatches,
      int failedMatches,
      List<MatchRefreshResult> matches) {}

  public record MatchRefreshResult(
      Long matchId,
      String status,
      Instant computedAt,
      String insufficientDataReason,
      String error) {}
}
