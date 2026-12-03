package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.SeasonApplicationService;
import com.h2football.module.match.application.MatchApplicationService;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Discovers SofaScore event identifiers from the current seasons already stored in the database
 * and synchronizes their detail streams. Match discovery itself remains owned by Match Sync.
 */
@Service
public class SofaScoreCurrentSeasonMatchDetailIngestionService {
  private static final Logger log =
      LoggerFactory.getLogger(SofaScoreCurrentSeasonMatchDetailIngestionService.class);
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SeasonApplicationService seasons;
  private final MatchApplicationService matches;
  private final ExternalIdentityService identities;
  private final SofaScoreMatchDetailIngestionService details;

  public SofaScoreCurrentSeasonMatchDetailIngestionService(
      SeasonApplicationService seasons,
      MatchApplicationService matches,
      ExternalIdentityService identities,
      SofaScoreMatchDetailIngestionService details) {
    this.seasons = seasons;
    this.matches = matches;
    this.identities = identities;
    this.details = details;
  }

  public CurrentSeasonDetailSyncResult sync() {
    var currentSeasons = seasons.findCurrentForActiveLeagues();
    Set<Long> eventIds = new TreeSet<>();
    List<SeasonDiscoveryResult> seasonResults = new ArrayList<>();
    int discoveredMatches = 0;
    int missingProviderMappings = 0;

    for (var season : currentSeasons) {
      long seasonId = season.getId();
      try {
        var seasonMatches = matches.findBySeason(seasonId);
        int mapped = 0;
        int missing = 0;
        for (var match : seasonMatches) {
          discoveredMatches++;
          var externalId =
              identities.findExternalId(ResourceType.MATCH, PROVIDER, match.getId());
          if (externalId.isEmpty()) {
            missing++;
            continue;
          }
          long eventId = parseEventId(externalId.get(), match.getId());
          eventIds.add(eventId);
          mapped++;
        }
        missingProviderMappings += missing;
        seasonResults.add(
            new SeasonDiscoveryResult(seasonId, seasonMatches.size(), mapped, missing, null));
      } catch (RuntimeException exception) {
        String message = messageOf(exception);
        log.error(
            "Could not discover SofaScore match details for canonical season {}",
            seasonId,
            exception);
        seasonResults.add(new SeasonDiscoveryResult(seasonId, 0, 0, 0, message));
      }
    }

    var detailResult = details.sync(eventIds);
    log.info(
        "Completed current-season SofaScore match-detail synchronization: seasons={}, matches={}, mappedEvents={}, missingMappings={}, failures={}",
        currentSeasons.size(),
        discoveredMatches,
        eventIds.size(),
        missingProviderMappings,
        detailResult.failures().size());

    return new CurrentSeasonDetailSyncResult(
        currentSeasons.size(),
        discoveredMatches,
        eventIds.size(),
        missingProviderMappings,
        detailResult,
        List.copyOf(seasonResults));
  }

  private long parseEventId(String externalId, long canonicalMatchId) {
    try {
      long eventId = Long.parseLong(externalId);
      if (eventId <= 0) {
        throw new NumberFormatException("ID must be positive");
      }
      return eventId;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException(
          "Invalid SofaScore event identity for canonical match " + canonicalMatchId,
          exception);
    }
  }

  private String messageOf(RuntimeException exception) {
    return exception.getMessage() == null
        ? exception.getClass().getSimpleName()
        : exception.getMessage();
  }

  public record SeasonDiscoveryResult(
      long canonicalSeasonId,
      int discoveredMatches,
      int mappedMatches,
      int missingProviderMappings,
      String error) {}

  public record CurrentSeasonDetailSyncResult(
      int totalCurrentSeasons,
      int discoveredMatches,
      int mappedEvents,
      int missingProviderMappings,
      SofaScoreMatchDetailIngestionService.DetailSyncResult detailResult,
      List<SeasonDiscoveryResult> seasons) {}
}
