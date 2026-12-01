package com.h2football.module.ingestion.application;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class SofaScoreMasterDataIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;
  private final SofaScoreMasterDataProvider provider;
  private final MasterDataImportApplicationService masterData;

  public SofaScoreMasterDataIngestionService(SofaScoreMasterDataProvider provider, MasterDataImportApplicationService masterData) {
    this.provider = provider;
    this.masterData = masterData;
  }

  @Transactional
  public LeagueSyncResult syncLeagues(List<Long> selectedTournamentIds) {
    List<SofaScoreLeagueSnapshot> snapshots = provider.fetchLeagues(selectedTournamentIds);
    List<DiscoveredLeague> discovered = new ArrayList<>();
    int discoveredSeasons = 0, importedSeasons = 0, skippedSeasons = 0;
    for (SofaScoreLeagueSnapshot snapshot : snapshots) {
      var league = masterData.importLeague(PROVIDER, snapshot.externalId(), "SOFASCORE_" + snapshot.externalId(), snapshot.name());
      discoveredSeasons += snapshot.seasons().size();
      List<DiscoveredSeason> seasonResults = new ArrayList<>();
      for (SofaScoreSeasonSnapshot season : snapshot.seasons()) {
        seasonResults.add(new DiscoveredSeason(season.externalId(), season.seasonCode(), season.displayName(), season.current()));
        if (season.externalId() == null || season.externalId().isBlank()) skippedSeasons++;
        else {
          masterData.importSeason(PROVIDER, league, season.externalId(), season.seasonCode(), season.displayName());
          importedSeasons++;
        }
      }
      discovered.add(new DiscoveredLeague(snapshot.externalId(), snapshot.name(), List.copyOf(seasonResults)));
    }
    return new LeagueSyncResult(snapshots.size(), snapshots.size(), 0, discoveredSeasons, skippedSeasons, importedSeasons, List.copyOf(discovered), List.of());
  }

  public TeamSyncResult syncTeams(long tournamentId, long seasonId) {
    if (tournamentId <= 0 || seasonId <= 0) throw new IllegalArgumentException("IDs must be positive");
    var snapshots = provider.fetchTeams(tournamentId, seasonId);
    for (var snapshot : snapshots) masterData.importTeam(PROVIDER, snapshot.externalId(), snapshot.name());
    return new TeamSyncResult(snapshots.size(), snapshots.size(), 0, List.of());
  }

  /**
   * Synchronizes teams for the current SofaScore season of every tournament in the regional
   * catalogue. League and season identities are imported first so this also works on a fresh
   * master-data catalogue.
   */
  @Transactional
  public CurrentSeasonTeamSyncResult syncCurrentSeasonTeams() {
    List<SofaScoreLeagueSnapshot> leagues = provider.fetchLeagues(List.of());
    List<LeagueTeamSyncResult> results = new ArrayList<>();
    List<String> warnings = new ArrayList<>();
    int skippedLeagues = 0;
    int totalTeams = 0;

    for (SofaScoreLeagueSnapshot snapshot : leagues) {
      if (snapshot == null || snapshot.externalId() == null || snapshot.externalId().isBlank()) {
        skippedLeagues++;
        warnings.add("Skipped a catalogue entry without a valid tournament ID");
        continue;
      }

      List<SofaScoreSeasonSnapshot> currentSeasons =
          snapshot.seasons().stream().filter(SofaScoreSeasonSnapshot::current).toList();
      if (currentSeasons.size() != 1) {
        skippedLeagues++;
        warnings.add(
            "Skipped tournament " + snapshot.externalId()
                + ": expected exactly one current season but found " + currentSeasons.size());
        continue;
      }

      SofaScoreSeasonSnapshot currentSeason = currentSeasons.get(0);
      try {
        var league =
            masterData.importLeague(
                PROVIDER,
                snapshot.externalId(),
                "SOFASCORE_" + snapshot.externalId(),
                snapshot.name());
        masterData.importSeason(
            PROVIDER,
            league,
            currentSeason.externalId(),
            currentSeason.seasonCode(),
            currentSeason.displayName());

        long tournamentId = Long.parseLong(snapshot.externalId());
        long seasonId = Long.parseLong(currentSeason.externalId());
        var teams = provider.fetchTeams(tournamentId, seasonId);
        for (var team : teams) {
          masterData.importTeam(PROVIDER, team.externalId(), team.name());
        }
        totalTeams += teams.size();
        results.add(
            new LeagueTeamSyncResult(
                snapshot.externalId(),
                snapshot.name(),
                currentSeason.externalId(),
                currentSeason.displayName(),
                teams.size()));
      } catch (RuntimeException exception) {
        skippedLeagues++;
        warnings.add(
            "Failed to synchronize tournament " + snapshot.externalId()
                + ": " + exception.getMessage());
      }
    }

    return new CurrentSeasonTeamSyncResult(
        leagues.size(), results.size(), skippedLeagues, totalTeams, List.copyOf(results),
        List.copyOf(warnings));
  }

  public record LeagueTeamSyncResult(
      String tournamentExternalId, String leagueName, String seasonExternalId,
      String seasonName, int discoveredTeams) {}

  public record CurrentSeasonTeamSyncResult(
      int discoveredLeagues, int synchronizedLeagues, int skippedLeagues, int importedTeams,
      List<LeagueTeamSyncResult> leagues, List<String> warnings) {}

  public record DiscoveredSeason(String externalId, String seasonCode, String displayName, boolean current) {
  }

  public record DiscoveredLeague(String externalId, String name, List<DiscoveredSeason> seasons) {
  }

  public record LeagueSyncResult(int discoveredLeagues, int importedLeagues, int skippedLeagues, int discoveredSeasons,
                                 int skippedSeasons, int importedSeasons, List<DiscoveredLeague> leagues,
                                 List<String> warnings) {
  }

  public record TeamSyncResult(int discoveredTeams, int importedTeams, int skippedTeams, List<String> warnings) {
  }
}
