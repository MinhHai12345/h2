package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SofaScoreMasterDataIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SofaScoreMasterDataProvider provider;
  private final MasterDataImportApplicationService masterData;
  private final ExternalIdentityService identities;

  public SofaScoreMasterDataIngestionService(
      SofaScoreMasterDataProvider provider,
      MasterDataImportApplicationService masterData,
      ExternalIdentityService identities) {
    this.provider = provider;
    this.masterData = masterData;
    this.identities = identities;
  }

  @Transactional
  public LeagueSyncResult syncLeagues(List<Long> selectedTournamentIds) {
    List<SofaScoreLeagueSnapshot> snapshots = provider.fetchLeagues(selectedTournamentIds);
    List<DiscoveredLeague> discovered = new ArrayList<>();
    int discoveredSeasons = 0;
    int importedSeasons = 0;
    int skippedSeasons = 0;

    for (SofaScoreLeagueSnapshot snapshot : snapshots) {
      var league =
          masterData.importLeague(
              PROVIDER,
              snapshot.externalId(),
              "SOFASCORE_" + snapshot.externalId(),
              snapshot.name(),
              snapshot.slug(),
              snapshot.logoUrl());
      identities.updateProviderSlugs(
          ResourceType.LEAGUE,
          PROVIDER,
          snapshot.externalId(),
          snapshot.slug(),
          snapshot.categorySlug());

      discovered.add(new DiscoveredLeague(snapshot.externalId(), snapshot.name(), List.of()));
    }
    return new LeagueSyncResult(
        snapshots.size(),
        snapshots.size(),
        0,
        discoveredSeasons,
        skippedSeasons,
        importedSeasons,
        List.copyOf(discovered),
        List.of());
  }


  @Transactional
  public SeasonSyncResult syncSeasons() {
    List<ExternalIdentity> leagueIdentities =
        identities.findAllActiveIdentities(ResourceType.LEAGUE, PROVIDER);
    int discoveredSeasons = 0;
    int importedSeasons = 0;
    int skippedSeasons = 0;
    List<DiscoveredSeasonItem> discovered = new ArrayList<>();
    List<String> warnings = new ArrayList<>();

    for (ExternalIdentity leagueIdentity : leagueIdentities) {
      if (leagueIdentity.getExternalId() == null || leagueIdentity.getExternalId().isBlank()) {
        warnings.add("Skipped seasons because the stored SofaScore league identifier is invalid");
        skippedSeasons++;
        continue;
      }
      League league = masterData.findLeagueById(leagueIdentity.getCanonicalId())
          .orElse(null);
      if (league == null) {
        warnings.add("Skipped seasons because canonical league "
            + leagueIdentity.getCanonicalId() + " no longer exists");
        skippedSeasons++;
        continue;
      }
      long tournamentId;
      try {
        tournamentId = Long.parseLong(leagueIdentity.getExternalId());
      } catch (NumberFormatException exception) {
        warnings.add("Skipped seasons for invalid stored SofaScore league ID "
            + leagueIdentity.getExternalId());
        skippedSeasons++;
        continue;
      }
      List<SofaScoreSeasonSnapshot> seasons = provider.fetchSeasons(tournamentId);
      discoveredSeasons += seasons.size();
      for (SofaScoreSeasonSnapshot season : seasons) {
        if (season == null || season.externalId() == null || season.externalId().isBlank()) {
          skippedSeasons++;
          continue;
        }
        masterData.importSeason(
            PROVIDER, league, season.externalId(), season.seasonCode(),
            season.displayName(), season.current());
        importedSeasons++;
        discovered.add(new DiscoveredSeasonItem(
            leagueIdentity.getExternalId(), league.getName(), season.externalId(),
            season.seasonCode(), season.displayName(), season.current()));
      }
    }
    return new SeasonSyncResult(
        leagueIdentities.size(), discoveredSeasons, importedSeasons, skippedSeasons,
        List.copyOf(discovered), List.copyOf(warnings));
  }

  @Transactional
  public TeamSyncResult syncTeams(long tournamentId, long seasonId) {
    if (tournamentId <= 0 || seasonId <= 0) {
      throw new IllegalArgumentException("IDs must be positive");
    }
    ExternalIdentity leagueIdentity =
        identities
            .findIdentityByExternalId(
                ResourceType.LEAGUE, PROVIDER, Long.toString(tournamentId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "No SofaScore tournament mapping exists for tournament " + tournamentId));
    if (leagueIdentity.getSlug() == null || leagueIdentity.getCategorySlug() == null) {
      throw new IllegalStateException(
          "SofaScore league slug metadata is missing; synchronize leagues before teams");
    }
    var snapshots =
        provider.fetchTeams(
            tournamentId, seasonId, leagueIdentity.getCategorySlug(), leagueIdentity.getSlug());
    int importedTeams = 0;
    int skippedTeams = 0;
    List<String> warnings = new ArrayList<>();
    for (var snapshot : snapshots) {
      if (snapshot == null
          || snapshot.externalId() == null
          || snapshot.externalId().isBlank()
          || snapshot.name() == null
          || snapshot.name().isBlank()) {
        skippedTeams++;
        warnings.add("Skipped SofaScore team without a valid external ID and name");
        continue;
      }
      masterData.importTeam(
          PROVIDER,
          snapshot.externalId(),
          snapshot.name(),
          snapshot.shortName(),
          snapshot.slug(),
          snapshot.logoUrl());
      identities.updateProviderSlugs(
          ResourceType.TEAM, PROVIDER, snapshot.externalId(), snapshot.slug(), null);
      importedTeams++;
    }
    return new TeamSyncResult(
        snapshots.size(), importedTeams, skippedTeams, List.copyOf(warnings));
  }

  public record DiscoveredSeasonItem(
      String tournamentExternalId, String leagueName, String externalId,
      String seasonCode, String displayName, boolean current) {}

  public record SeasonSyncResult(
      int discoveredLeagues, int discoveredSeasons, int importedSeasons,
      int skippedSeasons, List<DiscoveredSeasonItem> seasons, List<String> warnings) {}

  public record DiscoveredSeason(
      String externalId, String seasonCode, String displayName, boolean current) {}

  public record DiscoveredLeague(
      String externalId, String name, List<DiscoveredSeason> seasons) {}

  public record LeagueSyncResult(
      int discoveredLeagues,
      int importedLeagues,
      int skippedLeagues,
      int discoveredSeasons,
      int skippedSeasons,
      int importedSeasons,
      List<DiscoveredLeague> leagues,
      List<String> warnings) {}

  public record TeamSyncResult(
      int discoveredTeams, int importedTeams, int skippedTeams, List<String> warnings) {}
}
