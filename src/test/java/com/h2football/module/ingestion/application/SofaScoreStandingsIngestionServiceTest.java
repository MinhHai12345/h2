package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.MasterDataImportApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamSeasonStandingRepository;
import com.h2football.module.provider.sofascore.SofaScoreMasterDataProvider;
import com.h2football.module.provider.sofascore.model.SofaScoreStandingSnapshot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SofaScoreStandingsIngestionServiceTest {
  private final ExternalIdentityService identities = mock(ExternalIdentityService.class);
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final SofaScoreMasterDataProvider provider = mock(SofaScoreMasterDataProvider.class);
  private final MasterDataImportApplicationService masterData =
      mock(MasterDataImportApplicationService.class);
  private final TeamSeasonStandingRepository standings = mock(TeamSeasonStandingRepository.class);
  private final SofaScoreStandingsIngestionService service =
      new SofaScoreStandingsIngestionService(identities, seasons, provider, masterData, standings);

  @Test
  void importsAndReplacesStandingsForMappedSeason() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    Team city = mock(Team.class);
    Team arsenal = mock(Team.class);
    when(league.getId()).thenReturn(10L);
    when(season.getId()).thenReturn(501L);
    when(season.getLeague()).thenReturn(league);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "96668"))
        .thenReturn(Optional.of(501L));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity("17", true)));
    when(seasons.findById(501L)).thenReturn(Optional.of(season));
    when(provider.fetchStandings(17L, 96668L, "england", "premier-league"))
        .thenReturn(
            List.of(snapshot("17", "Manchester City", 1, 24), snapshot("42", "Arsenal", 2, 20)));
    when(masterData.importTeam(Provider.SOFASCORE, "17", "Manchester City")).thenReturn(city);
    when(masterData.importTeam(Provider.SOFASCORE, "42", "Arsenal")).thenReturn(arsenal);
    when(city.getId()).thenReturn(100L);
    when(arsenal.getId()).thenReturn(101L);

    var result = service.sync(17L, 96668L);

    assertThat(result.canonicalSeasonId()).isEqualTo(501L);
    assertThat(result.importedStandingRows()).isEqualTo(2);
    assertThat(result.uniqueTeams()).isEqualTo(2);
    assertThat(result.tableTypes()).containsExactly("total");
    verify(standings).deleteAllBySeasonIdAndProviderAndTableType(501L, Provider.SOFASCORE, "total");
    verify(standings).saveAll(argThat(rows -> ((java.util.Collection<?>) rows).size() == 2));
  }

  @Test
  void rejectsTournamentThatDoesNotMatchTheMappedSeasonLeague() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(season.getLeague()).thenReturn(league);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "96668"))
        .thenReturn(Optional.of(501L));
    when(seasons.findById(501L)).thenReturn(Optional.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity("99", true)));

    assertThatThrownBy(() -> service.sync(17L, 96668L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not belong");
    verifyNoInteractions(provider, masterData, standings);
  }

  @Test
  void doesNotDeleteExistingRowsWhenProviderReturnsNoStandings() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(season.getLeague()).thenReturn(league);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "96668"))
        .thenReturn(Optional.of(501L));
    when(seasons.findById(501L)).thenReturn(Optional.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity("17", true)));
    when(provider.fetchStandings(17L, 96668L, "england", "premier-league")).thenReturn(List.of());

    assertThatThrownBy(() -> service.sync(17L, 96668L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("no standing rows");
    verify(standings, never())
        .deleteAllBySeasonIdAndProviderAndTableType(anyLong(), any(), anyString());
  }

  private ExternalIdentity mappedLeagueIdentity(String externalId, boolean includeSlugs) {
    ExternalIdentity identity =
        new ExternalIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, externalId, 10L);
    if (includeSlugs) {
      identity.updateSlugs("premier-league", "england");
    }
    return identity;
  }

  @Test
  void rejectsMissingLeagueSlugsBeforeLoadingThePage() {
    League league = mock(League.class);
    Season season = mock(Season.class);
    when(league.getId()).thenReturn(10L);
    when(season.getLeague()).thenReturn(league);
    when(identities.findCanonicalId(ResourceType.SEASON, Provider.SOFASCORE, "96668"))
        .thenReturn(Optional.of(501L));
    when(seasons.findById(501L)).thenReturn(Optional.of(season));
    when(identities.findIdentity(ResourceType.LEAGUE, Provider.SOFASCORE, 10L))
        .thenReturn(Optional.of(mappedLeagueIdentity("17", false)));

    assertThatThrownBy(() -> service.sync(17L, 96668L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("slug metadata is missing");
    verifyNoInteractions(provider, masterData, standings);
  }

  private SofaScoreStandingSnapshot snapshot(
      String teamId, String teamName, int position, int points) {
    return new SofaScoreStandingSnapshot(
        teamId,
        teamName,
        "total",
        "Premier League 26/27",
        position,
        9,
        8,
        0,
        1,
        20,
        5,
        points,
        "Champions League");
  }
}
