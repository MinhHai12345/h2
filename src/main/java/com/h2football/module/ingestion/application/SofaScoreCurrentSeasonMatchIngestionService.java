package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.SeasonApplicationService;
import com.h2football.module.masterdata.domain.model.Season;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Synchronizes every current season belonging to an active canonical league.
 *
 * <p>Provider identifiers are resolved exclusively through external identities; canonical
 * database IDs are never assumed to be SofaScore IDs. A failure is isolated to its season so
 * remaining leagues and seasons can still be ingested.
 */
@Service
public class SofaScoreCurrentSeasonMatchIngestionService {
  private static final Logger log =
      LoggerFactory.getLogger(SofaScoreCurrentSeasonMatchIngestionService.class);
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SeasonApplicationService seasons;
  private final ExternalIdentityService identities;
  private final SofaScoreSeasonMatchIngestionService seasonMatchIngestion;

  public SofaScoreCurrentSeasonMatchIngestionService(
      SeasonApplicationService seasons,
      ExternalIdentityService identities,
      SofaScoreSeasonMatchIngestionService seasonMatchIngestion) {
    this.seasons = seasons;
    this.identities = identities;
    this.seasonMatchIngestion = seasonMatchIngestion;
  }

  @Transactional(readOnly = true)
  public CurrentSeasonSyncResult sync() {
    List<Season> currentSeasons = seasons.findCurrentForActiveLeagues();
    List<SeasonSyncItem> results = new ArrayList<>();
    int succeeded = 0;
    int failed = 0;
    int skipped = 0;
    int discoveredMatches = 0;
    int createdMatches = 0;
    int updatedMatches = 0;

    for (Season season : currentSeasons) {
      long canonicalSeasonId = season.getId();
      long canonicalLeagueId = season.getLeague().getId();
      String leagueName = season.getLeague().getName();
      try {
        String tournamentExternalId =
            identities
                .findExternalId(ResourceType.LEAGUE, PROVIDER, canonicalLeagueId)
                .orElseThrow(
                    () ->
                        new IllegalStateException(
                            "SofaScore league mapping is missing for canonical league "
                                + canonicalLeagueId));
        String seasonExternalId =
            identities
                .findExternalId(ResourceType.SEASON, PROVIDER, canonicalSeasonId)
                .orElseThrow(
                    () ->
                        new IllegalStateException(
                            "SofaScore season mapping is missing for canonical season "
                                + canonicalSeasonId));

        long tournamentId = parseProviderId(tournamentExternalId, "league");
        long sofaSeasonId = parseProviderId(seasonExternalId, "season");
        var syncResult =
            seasonMatchIngestion.sync(tournamentId, sofaSeasonId, canonicalSeasonId);

        succeeded++;
        discoveredMatches += syncResult.discoveredEvents();
        createdMatches += syncResult.createdMatches();
        updatedMatches += syncResult.updatedMatches();
        results.add(
            SeasonSyncItem.succeeded(
                canonicalLeagueId,
                leagueName,
                canonicalSeasonId,
                season.getDisplayName(),
                tournamentId,
                sofaSeasonId,
                syncResult));
      } catch (RuntimeException exception) {
        failed++;
        String message =
            exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        log.error(
            "SofaScore match synchronization failed for league {} season {}",
            canonicalLeagueId,
            canonicalSeasonId,
            exception);
        results.add(
            SeasonSyncItem.failed(
                canonicalLeagueId,
                leagueName,
                canonicalSeasonId,
                season.getDisplayName(),
                message));
      }
    }

    if (currentSeasons.isEmpty()) {
      skipped++;
      log.info("No current seasons were found for active canonical leagues");
    }

    return new CurrentSeasonSyncResult(
        currentSeasons.size(),
        succeeded,
        failed,
        skipped,
        discoveredMatches,
        createdMatches,
        updatedMatches,
        List.copyOf(results));
  }

  private long parseProviderId(String externalId, String resource) {
    try {
      long value = Long.parseLong(externalId);
      if (value <= 0) {
        throw new NumberFormatException("ID must be positive");
      }
      return value;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException(
          "Invalid SofaScore " + resource + " external ID: " + externalId, exception);
    }
  }

  public record CurrentSeasonSyncResult(
      int totalCurrentSeasons,
      int succeededSeasons,
      int failedSeasons,
      int skippedSeasons,
      int discoveredMatches,
      int createdMatches,
      int updatedMatches,
      List<SeasonSyncItem> seasons) {}

  public record SeasonSyncItem(
      long canonicalLeagueId,
      String leagueName,
      long canonicalSeasonId,
      String seasonName,
      Long sofaScoreLeagueId,
      Long sofaScoreSeasonId,
      boolean success,
      String error,
      SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult result) {
    static SeasonSyncItem succeeded(
        long leagueId,
        String leagueName,
        long seasonId,
        String seasonName,
        long sofaLeagueId,
        long sofaSeasonId,
        SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult result) {
      return new SeasonSyncItem(
          leagueId,
          leagueName,
          seasonId,
          seasonName,
          sofaLeagueId,
          sofaSeasonId,
          true,
          null,
          result);
    }

    static SeasonSyncItem failed(
        long leagueId,
        String leagueName,
        long seasonId,
        String seasonName,
        String error) {
      return new SeasonSyncItem(
          leagueId, leagueName, seasonId, seasonName, null, null, false, error, null);
    }
  }
}
