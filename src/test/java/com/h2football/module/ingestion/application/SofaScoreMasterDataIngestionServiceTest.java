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
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreLeagueSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreSeasonSnapshot;
import com.h2football.module.provider.sofascore.model.SofaScoreTeamSnapshot;
import java.util.List;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataIngestionServiceTest {
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData =
      mock(MasterDataImportApplicationService.class);
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SofaScoreMasterDataIngestionService service =
      new SofaScoreMasterDataIngestionService(provider, masterData, identities);

  @Test
  void syncLeaguesImportsOnlyLeagueMasterDataAndStoresProviderSlugs() {
    when(masterData.importLeague(
            Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League",
            "premier-league",
            "https://img.sofascore.com/api/v1/unique-tournament/17/image"))
        .thenReturn(mock(League.class));
    when(provider.fetchLeagues(List.of(17L)))
        .thenReturn(
            List.of(
                new SofaScoreLeagueSnapshot(
                    "17", "Premier League", "premier-league", "england",
                    "https://img.sofascore.com/api/v1/unique-tournament/17/image",
                    List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)))));

    var result = service.syncLeagues(List.of(17L));

    assertThat(result.importedLeagues()).isEqualTo(1);
    assertThat(result.importedSeasons()).isZero();
    verify(masterData).importLeague(
        Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League",
        "premier-league",
        "https://img.sofascore.com/api/v1/unique-tournament/17/image");
    verify(masterData, never()).importSeason(any(), any(), any(), any(), any(), anyBoolean());
    verify(identities).updateProviderSlugs(
        ResourceType.LEAGUE, Provider.SOFASCORE, "17", "premier-league", "england");
  }

  @Test
  void syncSeasonsImportsSeasonsUsingTheCanonicalLeagueReturnedByImport() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(masterData.importLeague(
            Provider.SOFASCORE, "17", "SOFASCORE_17", "Premier League",
            "premier-league",
            "https://img.sofascore.com/api/v1/unique-tournament/17/image"))
        .thenReturn(league);
    when(masterData.importSeason(
            Provider.SOFASCORE, league, "52186", "2025", "2025/2026", true))
        .thenReturn(season);
    when(provider.fetchLeagues(List.of()))
        .thenReturn(List.of(new SofaScoreLeagueSnapshot(
            "17", "Premier League", "premier-league", "england",
            "https://img.sofascore.com/api/v1/unique-tournament/17/image", List.of())));
    when(provider.fetchSeasons(17L))
        .thenReturn(List.of(new SofaScoreSeasonSnapshot("52186", "2025", "2025/2026", true)));

    var result = service.syncSeasons();

    assertThat(result.discoveredSeasons()).isEqualTo(1);
    assertThat(result.importedSeasons()).isEqualTo(1);
    verify(masterData).importSeason(
        Provider.SOFASCORE, league, "52186", "2025", "2025/2026", true);
  }

  @Test
  void loadsTeamsUsingStoredLeagueSlugs() {
    ExternalIdentity leagueIdentity =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L);
    leagueIdentity.updateSlugs("premier-league", "england");
    when(identities.findIdentityByExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, "17"))
        .thenReturn(java.util.Optional.of(leagueIdentity));
    when(provider.fetchTeams(17L, 96668L, "england", "premier-league"))
        .thenReturn(List.of(new SofaScoreTeamSnapshot(
            "1", "Arsenal", "Arsenal", "arsenal",
            "https://img.sofascore.com/api/v1/team/1/image")));

    var result = service.syncTeams(17L, 96668L);

    assertThat(result.importedTeams()).isEqualTo(1);
    verify(provider).fetchTeams(17L, 96668L, "england", "premier-league");
    verify(masterData).importTeam(
        Provider.SOFASCORE, "1", "Arsenal", "Arsenal", "arsenal",
        "https://img.sofascore.com/api/v1/team/1/image");
    verify(identities).updateProviderSlugs(
        ResourceType.TEAM, Provider.SOFASCORE, "1", "arsenal", null);
  }

  @Test
  void rejectsTeamSyncWhenLeagueSlugsAreMissing() {
    when(identities.findIdentityByExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, "17"))
        .thenReturn(java.util.Optional.of(
            new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, "17", 10L)));

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.syncTeams(17L, 96668L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("slug metadata is missing");
    verifyNoInteractions(provider, masterData);
  }
}
