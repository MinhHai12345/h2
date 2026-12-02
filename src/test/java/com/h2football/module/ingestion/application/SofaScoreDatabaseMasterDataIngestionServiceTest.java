package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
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
  private final SofaScorePlayerRosterIngestionService rosters =
      mock(SofaScorePlayerRosterIngestionService.class);
  private final SofaScoreDatabaseMasterDataIngestionService service =
      new SofaScoreDatabaseMasterDataIngestionService(
          seasons, identities, provider, masterData, rosters);

  @Test
  void usesDatabaseSeasonsAndExistingProviderMappingsToImportTeamsAndRosters() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(season.getId()).thenReturn(501L);
    when(season.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(season.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(season.getLeague()).thenReturn(league);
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
                    "42", "Arsenal", "ARS", "arsenal", "https://img.sofascore.com/api/v1/team/42/image"),
                new SofaScoreTeamSnapshot(
                    "43", "Chelsea", "CHE", "chelsea", "https://img.sofascore.com/api/v1/team/43/image")));
    when(rosters.sync(42L))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(42L, 25, 25, 0));
    when(rosters.sync(43L))
        .thenReturn(
            new SofaScorePlayerRosterIngestionService.PlayerRosterSyncResult(43L, 24, 24, 0));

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
    verify(masterData)
        .importTeam(
            Provider.SOFASCORE,
            "42",
            "Arsenal",
            "ARS",
            "arsenal",
            "https://img.sofascore.com/api/v1/team/42/image");
    verify(masterData)
        .importTeam(
            Provider.SOFASCORE,
            "43",
            "Chelsea",
            "CHE",
            "chelsea",
            "https://img.sofascore.com/api/v1/team/43/image");
    verify(identities)
        .updateProviderSlugs(ResourceType.TEAM, Provider.SOFASCORE, "42", "arsenal", null);
    verify(identities)
        .updateProviderSlugs(ResourceType.TEAM, Provider.SOFASCORE, "43", "chelsea", null);
    verify(rosters).sync(42L);
    verify(rosters).sync(43L);
    verify(provider, never()).fetchLeagues(anyList());
  }

  @Test
  void fetchesEachTeamRosterOnlyOnceWhenTeamAppearsInMultipleSeasons() {
    League league = mock(League.class);
    Season first = mock(Season.class);
    Season second = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(first.getId()).thenReturn(501L);
    when(first.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(first.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(first.getLeague()).thenReturn(league);
    when(second.getId()).thenReturn(502L);
    when(second.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(second.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(second.getLeague()).thenReturn(league);
    when(seasons.findAll()).thenReturn(List.of(first, second));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity()));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 502L))
        .thenReturn(Optional.of("61643"));
    when(provider.fetchTeams(17L, 52186L, "england", "premier-league"))
        .thenReturn(
            List.of(
                new SofaScoreTeamSnapshot(
                    "42", "Arsenal", "ARS", "arsenal", "https://img.sofascore.com/api/v1/team/42/image")));
    when(provider.fetchTeams(17L, 61643L, "england", "premier-league"))
        .thenReturn(
            List.of(
                new SofaScoreTeamSnapshot(
                    "42", "Arsenal", "ARS", "arsenal", "https://img.sofascore.com/api/v1/team/42/image")));

    var result = service.sync();

    assertThat(result.synchronizedSeasons()).isEqualTo(2);
    assertThat(result.discoveredTeamRecords()).isEqualTo(2);
    assertThat(result.uniqueTeams()).isEqualTo(1);
    verify(rosters, times(1)).sync(42L);
  }

  private ExternalIdentity mappedLeagueIdentity() {
    ExternalIdentity identity =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L);
    identity.updateSlugs("premier-league", "england");
    return identity;
  }

  @Test
  void skipsSeasonWhenProviderMappingIsMissing() {
    Season season = mock(Season.class);
    League league = mock(League.class);
    when(season.getId()).thenReturn(501L);
    when(season.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(season.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(season.getLeague()).thenReturn(league);
    when(league.getId()).thenReturn(10L);
    when(seasons.findAll()).thenReturn(List.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.empty());
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));

    var result = service.sync();

    assertThat(result.skippedSeasons()).isEqualTo(1);
    assertThat(result.warnings()).hasSize(1);
    verifyNoInteractions(provider, masterData, rosters);
  }

  @Test
  void skipsSeasonWhenLeagueSlugMetadataIsMissing() {
    Season season = mock(Season.class);
    League league = mock(League.class);
    when(season.getId()).thenReturn(501L);
    when(season.getStartDate()).thenReturn(LocalDate.now().minusDays(5));
    when(season.getEndDate()).thenReturn(LocalDate.now().plusDays(5));
    when(season.getLeague()).thenReturn(league);
    when(league.getId()).thenReturn(10L);
    when(seasons.findAll()).thenReturn(List.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L)));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 501L))
        .thenReturn(Optional.of("52186"));

    var result = service.sync();

    assertThat(result.skippedSeasons()).isEqualTo(1);
    assertThat(result.warnings()).anyMatch(warning -> warning.contains("slug metadata is missing"));
    verifyNoInteractions(provider, masterData, rosters);
  }
}
