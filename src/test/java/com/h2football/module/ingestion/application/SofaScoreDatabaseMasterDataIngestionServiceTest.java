package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.application.TeamSeasonApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScoreDatabaseMasterDataIngestionServiceTest {
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData =
      mock(MasterDataImportApplicationService.class);
  private final TeamSeasonApplicationService teamSeasons = mock(TeamSeasonApplicationService.class);
  private final SofaScorePlayerRosterIngestionService rosters =
      mock(SofaScorePlayerRosterIngestionService.class);
  private final SofaScoreDatabaseMasterDataIngestionService service =
      new SofaScoreDatabaseMasterDataIngestionService(
          seasons, identities, provider, masterData, teamSeasons, rosters);

  @Test
  void createsTeamSeasonAndImportsRosterMembershipsForCurrentSeason() {
    League league = mock(League.class);
    Season season = currentSeason(501L, league);
    Team arsenal = mock(Team.class);
    Team chelsea = mock(Team.class);
    TeamSeason arsenalSeason = mock(TeamSeason.class);
    TeamSeason chelseaSeason = mock(TeamSeason.class);
    when(arsenal.getId()).thenReturn(42L);
    when(chelsea.getId()).thenReturn(43L);
    when(arsenalSeason.getTeam()).thenReturn(arsenal);
    when(arsenalSeason.getSeason()).thenReturn(season);
    when(chelseaSeason.getTeam()).thenReturn(chelsea);
    when(chelseaSeason.getSeason()).thenReturn(season);
    when(season.getId()).thenReturn(501L);
    when(league.getId()).thenReturn(10L);
    when(seasons.findAll()).thenReturn(List.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity()));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));
    when(provider.fetchTeams(17L, 52186L, "england", "premier-league"))
        .thenReturn(
            List.of(
                new SofaScoreTeamSnapshot(
                    "42",
                    "Arsenal",
                    "ARS",
                    "arsenal",
                    "https://img.sofascore.com/api/v1/team/42/image"),
                new SofaScoreTeamSnapshot(
                    "43",
                    "Chelsea",
                    "CHE",
                    "chelsea",
                    "https://img.sofascore.com/api/v1/team/43/image")));
    when(masterData.importTeam(
            Provider.SOFASCORE,
            "42",
            "Arsenal",
            "ARS",
            "arsenal",
            "https://img.sofascore.com/api/v1/team/42/image"))
        .thenReturn(arsenal);
    when(masterData.importTeam(
            Provider.SOFASCORE,
            "43",
            "Chelsea",
            "CHE",
            "chelsea",
            "https://img.sofascore.com/api/v1/team/43/image"))
        .thenReturn(chelsea);
    when(teamSeasons.upsert(arsenal, season)).thenReturn(arsenalSeason);
    when(teamSeasons.upsert(chelsea, season)).thenReturn(chelseaSeason);
    when(rosters.sync(42L, arsenalSeason))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(42L, 25, 25, 0, 25));
    when(rosters.sync(43L, chelseaSeason))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(43L, 24, 24, 0, 24));

    var result = service.sync();

    assertThat(result.databaseSeasons()).isEqualTo(1);
    assertThat(result.currentSeasons()).isEqualTo(1);
    assertThat(result.synchronizedSeasons()).isEqualTo(1);
    assertThat(result.skippedSeasons()).isZero();
    assertThat(result.discoveredTeamRecords()).isEqualTo(2);
    assertThat(result.uniqueTeams()).isEqualTo(2);
    assertThat(result.rosterRequests()).isEqualTo(2);
    assertThat(result.discoveredPlayerRecords()).isEqualTo(49);
    assertThat(result.importedPlayerProfiles()).isEqualTo(49);
    assertThat(result.upsertedMemberships()).isEqualTo(49);
    assertThat(result.closedMemberships()).isZero();
    verify(teamSeasons).upsert(arsenal, season);
    verify(teamSeasons).upsert(chelsea, season);
    verify(rosters).sync(42L, arsenalSeason);
    verify(rosters).sync(43L, chelseaSeason);
    verify(identities)
        .updateProviderSlugs(ResourceType.TEAM, Provider.SOFASCORE, "42", "arsenal", null);
    verify(identities)
        .updateProviderSlugs(ResourceType.TEAM, Provider.SOFASCORE, "43", "chelsea", null);
    verify(provider, never()).fetchLeagues(anyList());
  }

  @Test
  void synchronizesMembershipsSeparatelyForEachSeasonWhenTeamAppearsMoreThanOnce() {
    League league = mock(League.class);
    Season first = currentSeason(501L, league);
    Season second = currentSeason(502L, league);
    Team arsenal = mock(Team.class);
    TeamSeason firstTeamSeason = mock(TeamSeason.class);
    TeamSeason secondTeamSeason = mock(TeamSeason.class);
    when(league.getId()).thenReturn(10L);
    when(arsenal.getId()).thenReturn(42L);
    when(first.getId()).thenReturn(501L);
    when(second.getId()).thenReturn(502L);
    when(firstTeamSeason.getSeason()).thenReturn(first);
    when(firstTeamSeason.getTeam()).thenReturn(arsenal);
    when(secondTeamSeason.getSeason()).thenReturn(second);
    when(secondTeamSeason.getTeam()).thenReturn(arsenal);
    when(seasons.findAll()).thenReturn(List.of(first, second));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity()));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 502L))
        .thenReturn(Optional.of("61643"));
    when(provider.fetchTeams(17L, 52186L, "england", "premier-league"))
        .thenReturn(List.of(new SofaScoreTeamSnapshot("42", "Arsenal", "ARS", "arsenal", null)));
    when(provider.fetchTeams(17L, 61643L, "england", "premier-league"))
        .thenReturn(List.of(new SofaScoreTeamSnapshot("42", "Arsenal", "ARS", "arsenal", null)));
    when(masterData.importTeam(Provider.SOFASCORE, "42", "Arsenal", "ARS", "arsenal", null))
        .thenReturn(arsenal);
    when(teamSeasons.upsert(arsenal, first)).thenReturn(firstTeamSeason);
    when(teamSeasons.upsert(arsenal, second)).thenReturn(secondTeamSeason);
    when(rosters.sync(42L, firstTeamSeason))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(42L, 2, 2, 0, 2));
    when(rosters.sync(42L, secondTeamSeason))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(42L, 2, 2, 0, 2));

    var result = service.sync();

    assertThat(result.synchronizedSeasons()).isEqualTo(2);
    assertThat(result.discoveredTeamRecords()).isEqualTo(2);
    assertThat(result.uniqueTeams()).isEqualTo(1);
    assertThat(result.rosterRequests()).isEqualTo(2);
    assertThat(result.upsertedMemberships()).isEqualTo(4);
    assertThat(result.closedMemberships()).isZero();
    verify(rosters).sync(42L, firstTeamSeason);
    verify(rosters).sync(42L, secondTeamSeason);
  }

  private Season currentSeason(Long seasonId, League league) {
    Season season = mock(Season.class);
    when(season.getId()).thenReturn(seasonId);
    when(season.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(season.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(season.getLeague()).thenReturn(league);
    return season;
  }

  private ExternalIdentity mappedLeagueIdentity() {
    ExternalIdentity identity =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L);
    identity.updateSlugs("premier-league", "england");
    return identity;
  }

  @Test
  void skipsSeasonWhenProviderMappingIsMissing() {
    Season season = currentSeason(501L, mock(League.class));
    when(season.getLeague().getId()).thenReturn(10L);
    when(seasons.findAll()).thenReturn(List.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.empty());
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));

    var result = service.sync();

    assertThat(result.skippedSeasons()).isEqualTo(1);
    assertThat(result.warnings()).hasSize(1);
    verifyNoInteractions(provider, masterData, teamSeasons, rosters);
  }

  @Test
  void skipsSeasonWhenLeagueSlugMetadataIsMissing() {
    Season season = currentSeason(501L, mock(League.class));
    when(season.getLeague().getId()).thenReturn(10L);
    when(seasons.findAll()).thenReturn(List.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(
            Optional.of(new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L)));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));

    var result = service.sync();

    assertThat(result.skippedSeasons()).isEqualTo(1);
    assertThat(result.warnings()).anyMatch(warning -> warning.contains("slug metadata is missing"));
    verifyNoInteractions(provider, masterData, teamSeasons, rosters);
  }
}
