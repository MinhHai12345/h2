package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Synchronizes SofaScore matches for every season marked as current in canonical master data. */
@Service
public class SofaScoreCurrentSeasonMatchIngestionService {
  private static final Logger log =
      LoggerFactory.getLogger(SofaScoreCurrentSeasonMatchIngestionService.class);
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SeasonRepository seasons;
  private final ExternalIdentityService identities;
  private final SofaScoreSeasonMatchIngestionService seasonMatches;

  public SofaScoreCurrentSeasonMatchIngestionService(
      SeasonRepository seasons,
      ExternalIdentityService identities,
      SofaScoreSeasonMatchIngestionService seasonMatches) {
    this.seasons = seasons;
    this.identities = identities;
    this.seasonMatches = seasonMatches;
  }

  @Transactional
  public CurrentSeasonMatchSyncResult sync() {
    List<Season> currentSeasons = seasons.findAllByCurrentTrueOrderByStartDateDesc();
    List<SeasonSyncResult> results = new ArrayList<>();

    for (Season season : currentSeasons) {
      if (Thread.currentThread().isInterrupted()) {
        throw new IllegalStateException("SofaScore current-season synchronization was interrupted");
      }

      Long canonicalSeasonId = season.getId();
      Long canonicalLeagueId = season.getLeague().getId();
      var seasonIdentity =
          identities.findIdentity(ResourceType.SEASON, PROVIDER, canonicalSeasonId);
      var leagueIdentity =
          identities.findIdentity(ResourceType.LEAGUE, PROVIDER, canonicalLeagueId);

      if (seasonIdentity.isEmpty() || leagueIdentity.isEmpty()) {
        String reason =
            seasonIdentity.isEmpty()
                ? "SofaScore season identity is missing"
                : "SofaScore league identity is missing";
        results.add(SeasonSyncResult.skipped(canonicalSeasonId, season.getDisplayName(), reason));
        log.warn(
            "Skipping current season match synchronization: canonicalSeasonId={}, reason={}",
            canonicalSeasonId,
            reason);
        continue;
      }

      try {
        long sofaSeasonId = parseExternalId(seasonIdentity.get().getExternalId(), "season");
        long tournamentId = parseExternalId(leagueIdentity.get().getExternalId(), "league");
        var result = seasonMatches.sync(tournamentId, sofaSeasonId, canonicalSeasonId);
        results.add(
            SeasonSyncResult.succeeded(
                canonicalSeasonId, season.getDisplayName(), tournamentId, sofaSeasonId, result));
      } catch (RuntimeException exception) {
        if (Thread.currentThread().isInterrupted()) {
          throw new IllegalStateException(
              "SofaScore current-season synchronization was interrupted", exception);
        }
        String reason =
            exception.getMessage() == null
                ? exception.getClass().getSimpleName()
                : exception.getMessage();
        log.error(
            "Current season match synchronization failed: canonicalSeasonId={}, season={}",
            canonicalSeasonId,
            season.getDisplayName(),
            exception);
        results.add(
            SeasonSyncResult.failed(canonicalSeasonId, season.getDisplayName(), reason));
      }
    }

    return new CurrentSeasonMatchSyncResult(
        currentSeasons.size(),
        (int) results.stream().filter(result -> result.status() == SyncStatus.SUCCEEDED).count(),
        (int) results.stream().filter(result -> result.status() == SyncStatus.SKIPPED).count(),
        (int) results.stream().filter(result -> result.status() == SyncStatus.FAILED).count(),
        List.copyOf(results));
  }

  private long parseExternalId(String externalId, String resource) {
    try {
      long value = Long.parseLong(externalId);
      if (value <= 0) throw new NumberFormatException("identifier must be positive");
      return value;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException(
          "Invalid SofaScore " + resource + " external identifier: " + externalId, exception);
    }
  }

  public enum SyncStatus {
    SUCCEEDED,
    SKIPPED,
    FAILED
  }

  public record SeasonSyncResult(
      Long canonicalSeasonId,
      String seasonName,
      SyncStatus status,
      Long tournamentId,
      Long sofaSeasonId,
      SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult result,
      String message) {
    private static SeasonSyncResult succeeded(
        Long canonicalSeasonId,
        String seasonName,
        long tournamentId,
        long sofaSeasonId,
        SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult result) {
      return new SeasonSyncResult(
          canonicalSeasonId,
          seasonName,
          SyncStatus.SUCCEEDED,
          tournamentId,
          sofaSeasonId,
          result,
          null);
    }

    private static SeasonSyncResult skipped(
        Long canonicalSeasonId, String seasonName, String message) {
      return new SeasonSyncResult(
          canonicalSeasonId, seasonName, SyncStatus.SKIPPED, null, null, null, message);
    }

    private static SeasonSyncResult failed(
        Long canonicalSeasonId, String seasonName, String message) {
      return new SeasonSyncResult(
          canonicalSeasonId, seasonName, SyncStatus.FAILED, null, null, null, message);
    }
  }

  public record CurrentSeasonMatchSyncResult(
      int totalCurrentSeasons,
      int succeededSeasons,
      int skippedSeasons,
      int failedSeasons,
      List<SeasonSyncResult> seasons) {}
}
