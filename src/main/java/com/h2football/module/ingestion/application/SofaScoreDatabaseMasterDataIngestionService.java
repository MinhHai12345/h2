package com.h2football.module.ingestion.application;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.ingestion.application.SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.application.TeamSeasonApplicationService;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class SofaScoreDatabaseMasterDataIngestionService {
  private static final Provider PROVIDER = Provider.SOFASCORE;

  private final SeasonRepository seasons;
  private final ExternalIdentityService identities;
  private final SofaScoreMasterDataProvider provider;
  private final MasterDataImportApplicationService masterData;
  private final TeamSeasonApplicationService teamSeasons;
  private final SofaScorePlayerRosterIngestionService playerRosters;

  public SofaScoreDatabaseMasterDataIngestionService(
      SeasonRepository seasons,
      ExternalIdentityService identities,
      SofaScoreMasterDataProvider provider,
      MasterDataImportApplicationService masterData,
      TeamSeasonApplicationService teamSeasons,
      SofaScorePlayerRosterIngestionService playerRosters) {
    this.seasons = seasons;
    this.identities = identities;
    this.provider = provider;
    this.masterData = masterData;
    this.teamSeasons = teamSeasons;
    this.playerRosters = playerRosters;
  }

  public DatabaseMasterDataSyncResult sync() {
    List<Season> storedSeasons = seasons.findAll();
    LocalDate today = LocalDate.now();
    List<Season> currentSeasons =
        storedSeasons.stream()
            .filter(
                season ->
                    !season.getStartDate().isAfter(today)
                        && !season.getEndDate().isBefore(today))
            .toList();
    List<SeasonTeamSyncResult> seasonResults = new ArrayList<>();
    List<String> warnings = new ArrayList<>();
    Set<Long> uniqueSofaScoreTeamIds = new LinkedHashSet<>();
    Set<String> rosterTargetKeys = new LinkedHashSet<>();
    List<RosterTarget> rosterTargets = new ArrayList<>();
    int skippedSeasons = 0;
    int discoveredTeams = 0;

    for (Season season : currentSeasons) {
      Long leagueId = season.getLeague().getId();
      var leagueIdentity = identities.findIdentity(ResourceType.LEAGUE, PROVIDER, leagueId);
      var seasonExternalId =
          identities.findExternalId(ResourceType.SEASON, PROVIDER, season.getId());

      if (leagueIdentity.isEmpty() || seasonExternalId.isEmpty()) {
        skippedSeasons++;
        warnings.add(
            "Skipped canonical season " + season.getId()
                + ": SofaScore league or season identity mapping is missing");
        continue;
      }

      try {
        ExternalIdentity mappedLeague = leagueIdentity.orElseThrow();
        if (mappedLeague.getSlug() == null || mappedLeague.getCategorySlug() == null) {
          skippedSeasons++;
          warnings.add(
              "Skipped canonical season " + season.getId()
                  + ": SofaScore league slug metadata is missing; synchronize leagues first");
          continue;
        }
        long tournamentId = parsePositiveId(mappedLeague.getExternalId(), "tournament");
        long sofaSeasonId = parsePositiveId(seasonExternalId.get(), "season");
        List<SofaScoreTeamSnapshot> teamSnapshots =
            provider.fetchTeams(
                tournamentId,
                sofaSeasonId,
                mappedLeague.getCategorySlug(),
                mappedLeague.getSlug());
        int importedForSeason = 0;
        for (SofaScoreTeamSnapshot teamSnapshot : teamSnapshots) {
          if (teamSnapshot == null
              || teamSnapshot.externalId() == null
              || teamSnapshot.externalId().isBlank()
              || teamSnapshot.name() == null
              || teamSnapshot.name().isBlank()) {
            warnings.add(
                "Skipped a team without a valid SofaScore ID and name in canonical season "
                    + season.getId());
            continue;
          }
          Team team =
              masterData.importTeam(
                  PROVIDER,
                  teamSnapshot.externalId(),
                  teamSnapshot.name(),
                  teamSnapshot.shortName(),
                  teamSnapshot.slug(),
                  teamSnapshot.logoUrl());
          identities.updateProviderSlugs(
              ResourceType.TEAM, PROVIDER, teamSnapshot.externalId(), teamSnapshot.slug(), null);
          TeamSeason teamSeason = teamSeasons.upsert(team, season);
          long sofaScoreTeamId = parsePositiveId(teamSnapshot.externalId(), "team");
          uniqueSofaScoreTeamIds.add(sofaScoreTeamId);
          String rosterKey = team.getId() + ":" + season.getId();
          if (rosterTargetKeys.add(rosterKey)) {
            rosterTargets.add(new RosterTarget(sofaScoreTeamId, teamSeason));
          }
          importedForSeason++;
        }
        discoveredTeams += importedForSeason;
        seasonResults.add(
            new SeasonTeamSyncResult(
                season.getId(),
                leagueId,
                tournamentId,
                sofaSeasonId,
                teamSnapshots.size(),
                importedForSeason));
      } catch (RuntimeException exception) {
        skippedSeasons++;
        warnings.add(
            "Failed to synchronize canonical season " + season.getId()
                + ": " + exception.getMessage());
      }
    }

    int rosterRequests = 0;
    int discoveredPlayers = 0;
    int importedPlayers = 0;
    int upsertedMemberships = 0;
    int closedMemberships = 0;
    for (RosterTarget target : rosterTargets) {
      try {
        PlayerRosterSyncResult roster =
            playerRosters.sync(target.sofaScoreTeamId(), target.teamSeason());
        rosterRequests++;
        discoveredPlayers += roster.discoveredPlayers();
        importedPlayers += roster.importedPlayers();
        upsertedMemberships += roster.upsertedMemberships();
        closedMemberships += roster.closedMemberships();
      } catch (RuntimeException exception) {
        warnings.add(
            "Failed to synchronize player roster for SofaScore team "
                + target.sofaScoreTeamId()
                + " in season "
                + target.teamSeason().getSeason().getId()
                + ": "
                + exception.getMessage());
      }
    }

    return new DatabaseMasterDataSyncResult(
        storedSeasons.size(),
        currentSeasons.size(),
        seasonResults.size(),
        skippedSeasons,
        discoveredTeams,
        uniqueSofaScoreTeamIds.size(),
        rosterRequests,
        discoveredPlayers,
        importedPlayers,
        upsertedMemberships,
        closedMemberships,
        List.copyOf(seasonResults),
        List.copyOf(warnings));
  }

  private long parsePositiveId(String value, String resource) {
    try {
      long id = Long.parseLong(value);
      if (id <= 0) {
        throw new NumberFormatException("ID must be positive");
      }
      return id;
    } catch (NumberFormatException exception) {
      throw new IllegalStateException(
          "Invalid SofaScore " + resource + " ID in external identity mapping: " + value,
          exception);
    }
  }

  private record RosterTarget(long sofaScoreTeamId, TeamSeason teamSeason) {}

  public record SeasonTeamSyncResult(
      Long canonicalSeasonId,
      Long canonicalLeagueId,
      long sofaScoreTournamentId,
      long sofaScoreSeasonId,
      int discoveredTeams,
      int importedTeams) {}

  public record DatabaseMasterDataSyncResult(
      int databaseSeasons,
      int currentSeasons,
      int synchronizedSeasons,
      int skippedSeasons,
      int discoveredTeamRecords,
      int uniqueTeams,
      int rosterRequests,
      int discoveredPlayerRecords,
      int importedPlayerProfiles,
      int upsertedMemberships,
      int closedMemberships,
      List<SeasonTeamSyncResult> seasons,
      List<String> warnings) {}
}
