package com.h2football.module.ingestion.application;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

/** Synchronizes every discoverable round for one SofaScore season. */
@Service
public class SofaScoreSeasonMatchIngestionService {
  private static final int MAX_PAGES_PER_ROUND = 50;

  private final SofaScoreMatchIngestionService matches;
  private final SofaScoreMatchDetailIngestionService matchDetails;

  public SofaScoreSeasonMatchIngestionService(
      SofaScoreMatchIngestionService matches,
      SofaScoreMatchDetailIngestionService matchDetails) {
    this.matches = matches;
    this.matchDetails = matchDetails;
  }

  public SeasonMatchSyncResult sync(long tournamentId, long sofaSeasonId, long canonicalSeasonId) {
    return matches.withProviderSession(
        () -> syncWithinSession(tournamentId, sofaSeasonId, canonicalSeasonId));
  }

  private SeasonMatchSyncResult syncWithinSession(
      long tournamentId, long sofaSeasonId, long canonicalSeasonId) {
    if (tournamentId <= 0 || sofaSeasonId <= 0 || canonicalSeasonId <= 0) {
      throw new IllegalArgumentException("All season identifiers must be positive");
    }

    List<SofaScoreDtos.TournamentRound> rounds =
        matches.fetchRounds(tournamentId, sofaSeasonId, canonicalSeasonId);
    if (rounds == null || rounds.isEmpty()) {
      throw new IllegalStateException(
          "SofaScore returned no rounds for tournament "
              + tournamentId
              + " and season "
              + sofaSeasonId);
    }

    List<RoundSyncResult> roundResults = new ArrayList<>();
    Set<Long> eventIds = new LinkedHashSet<>();
    int discovered = 0;
    int created = 0;
    int updated = 0;
    int skipped = 0;

    for (SofaScoreDtos.TournamentRound round : rounds) {
      ensureNotInterrupted();
      if (round == null || round.round() == null || round.round() <= 0) {
        throw new IllegalStateException("SofaScore returned an invalid round definition");
      }
      int roundDiscovered = 0;
      int roundCreated = 0;
      int roundUpdated = 0;
      int roundSkipped = 0;
      List<String> warnings = new ArrayList<>();
      boolean hasNextPage = true;
      int page = 0;
      while (hasNextPage && page < MAX_PAGES_PER_ROUND) {
        ensureNotInterrupted();
        var pageResult =
            matches.syncByRound(tournamentId, sofaSeasonId, canonicalSeasonId, round, page);
        var result = pageResult.result();
        roundDiscovered += result.discoveredEvents();
        roundCreated += result.createdMatches();
        roundUpdated += result.updatedMatches();
        roundSkipped += result.skippedEvents();
        warnings.addAll(result.warnings());
        eventIds.addAll(result.eventIds());
        hasNextPage = pageResult.hasNextPage();
        page++;
      }
      boolean pageLimitReached = hasNextPage;
      if (pageLimitReached) {
        warnings.add("Round pagination exceeded " + MAX_PAGES_PER_ROUND + " pages.");
      }
      discovered += roundDiscovered;
      created += roundCreated;
      updated += roundUpdated;
      skipped += roundSkipped;
      roundResults.add(
          new RoundSyncResult(
              round.round(),
              round.name(),
              round.slug(),
              round.prefix(),
              roundDiscovered,
              roundCreated,
              roundUpdated,
              roundSkipped,
              pageLimitReached,
              List.copyOf(warnings)));
    }

    var detailResult = matchDetails.sync(eventIds);
    if (detailResult.hasFailures()) {
      throw new IllegalStateException(
          "SofaScore match-detail ingestion completed with "
              + detailResult.failures().size()
              + " failed stream tasks");
    }

    List<String> warnings =
        roundResults.stream().flatMap(result -> result.warnings().stream()).toList();
    return new SeasonMatchSyncResult(
        tournamentId,
        sofaSeasonId,
        canonicalSeasonId,
        rounds.size(),
        discovered,
        created,
        updated,
        skipped,
        eventIds.size(),
        detailResult,
        List.copyOf(roundResults),
        warnings);
  }

  private void ensureNotInterrupted() {
    if (Thread.currentThread().isInterrupted()) {
      throw new IllegalStateException("SofaScore season synchronization was interrupted");
    }
  }

  public record RoundSyncResult(
      Integer round,
      String name,
      String slug,
      String prefix,
      int discoveredEvents,
      int createdMatches,
      int updatedMatches,
      int skippedEvents,
      boolean pageLimitReached,
      List<String> warnings) {}

  public record SeasonMatchSyncResult(
      long tournamentId,
      long sofaSeasonId,
      long canonicalSeasonId,
      int totalRounds,
      int discoveredEvents,
      int createdMatches,
      int updatedMatches,
      int skippedEvents,
      int uniqueEvents,
      SofaScoreMatchDetailIngestionService.DetailSyncResult matchDetails,
      List<RoundSyncResult> rounds,
      List<String> warnings) {}
}
