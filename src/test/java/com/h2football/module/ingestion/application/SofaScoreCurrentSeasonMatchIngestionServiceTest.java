package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.SeasonApplicationService;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreCurrentSeasonMatchIngestionServiceTest {
  private SeasonApplicationService seasons;
  private ExternalIdentityService identities;
  private SofaScoreSeasonMatchIngestionService seasonMatchIngestion;
  private SofaScoreCurrentSeasonMatchIngestionService service;

  @BeforeEach
  void setUp() {
    seasons = mock(SeasonApplicationService.class);
    identities = mock(ExternalIdentityService.class);
    seasonMatchIngestion = mock(SofaScoreSeasonMatchIngestionService.class);
    service =
        new SofaScoreCurrentSeasonMatchIngestionService(
            seasons, identities, seasonMatchIngestion);
  }

  @Test
  void syncResolvesProviderIdsAndProcessesEveryCurrentSeasonWithoutRequestParameters() {
    Season first = season(101L, 11L, "League A", "2026");
    Season second = season(202L, 22L, "League B", "2026");
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of(first, second));
    when(identities.findExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, 11L))
        .thenReturn(Optional.of("17"));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 101L))
        .thenReturn(Optional.of("52186"));
    when(identities.findExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, 22L))
        .thenReturn(Optional.of("8"));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 202L))
        .thenReturn(Optional.of("61627"));
    when(seasonMatchIngestion.sync(17L, 52186L, 101L)).thenReturn(syncResult(4, 2, 2));
    when(seasonMatchIngestion.sync(8L, 61627L, 202L)).thenReturn(syncResult(3, 1, 2));

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isEqualTo(2);
    assertThat(result.succeededSeasons()).isEqualTo(2);
    assertThat(result.failedSeasons()).isZero();
    assertThat(result.discoveredMatches()).isEqualTo(7);
    assertThat(result.createdMatches()).isEqualTo(3);
    assertThat(result.updatedMatches()).isEqualTo(4);
    verify(seasonMatchIngestion).sync(17L, 52186L, 101L);
    verify(seasonMatchIngestion).sync(8L, 61627L, 202L);
  }

  @Test
  void isolatesMissingProviderMappingAndContinuesWithNextSeason() {
    Season first = season(101L, 11L, "League A", "2026");
    Season second = season(202L, 22L, "League B", "2026");
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of(first, second));
    when(identities.findExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, 11L))
        .thenReturn(Optional.empty());
    when(identities.findExternalId(ResourceType.LEAGUE, Provider.SOFASCORE, 22L))
        .thenReturn(Optional.of("8"));
    when(identities.findExternalId(ResourceType.SEASON, Provider.SOFASCORE, 202L))
        .thenReturn(Optional.of("61627"));
    when(seasonMatchIngestion.sync(8L, 61627L, 202L)).thenReturn(syncResult(3, 1, 2));

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isEqualTo(2);
    assertThat(result.succeededSeasons()).isEqualTo(1);
    assertThat(result.failedSeasons()).isEqualTo(1);
    assertThat(result.seasons()).extracting(
        SofaScoreCurrentSeasonMatchIngestionService.SeasonSyncItem::success)
        .containsExactly(false, true);
    verify(seasonMatchIngestion).sync(8L, 61627L, 202L);
  }

  @Test
  void returnsEmptyResultWhenThereAreNoCurrentSeasons() {
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of());

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isZero();
    assertThat(result.succeededSeasons()).isZero();
    assertThat(result.failedSeasons()).isZero();
    assertThat(result.seasons()).isEmpty();
  }

  private Season season(long seasonId, long leagueId, String leagueName, String displayName) {
    League league = mock(League.class);
    when(league.getId()).thenReturn(leagueId);
    when(league.getName()).thenReturn(leagueName);
    Season season = mock(Season.class);
    when(season.getId()).thenReturn(seasonId);
    when(season.getLeague()).thenReturn(league);
    when(season.getDisplayName()).thenReturn(displayName);
    return season;
  }

  private SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult syncResult(
      int discovered, int created, int updated) {
    return new SofaScoreSeasonMatchIngestionService.SeasonMatchSyncResult(
        17L,
        52186L,
        101L,
        new SofaScoreMasterDataIngestionService.TeamSyncResult(0, 0, 0, List.of()),
        discovered,
        created,
        updated,
        0,
        discovered,
        SofaScoreMatchDetailIngestionService.DetailSyncResult.empty(),
        List.of(),
        List.of());
  }
}
