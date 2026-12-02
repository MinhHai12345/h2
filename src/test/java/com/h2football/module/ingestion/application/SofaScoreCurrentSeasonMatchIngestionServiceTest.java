package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreCurrentSeasonMatchIngestionServiceTest {
  private SeasonRepository seasons;
  private ExternalIdentityService identities;
  private SofaScoreSeasonMatchIngestionService seasonMatches;
  private SofaScoreCurrentSeasonMatchIngestionService service;

  @BeforeEach
  void setUp() {
    seasons = mock(SeasonRepository.class);
    identities = mock(ExternalIdentityService.class);
    seasonMatches = mock(SofaScoreSeasonMatchIngestionService.class);
    service = new SofaScoreCurrentSeasonMatchIngestionService(seasons, identities, seasonMatches);
  }

  @Test
  void syncsEveryCurrentSeasonUsingItsSofaScoreLeagueAndSeasonIdentities() {
    Season first = season(101L, 11L, "2026/27");
    Season second = season(202L, 22L, "2026");
    ExternalIdentity firstSeasonIdentity = identity("9001");
    ExternalIdentity firstLeagueIdentity = identity("17");
    ExternalIdentity secondSeasonIdentity = identity("9002");
    ExternalIdentity secondLeagueIdentity = identity("18");

    when(seasons.findAllByCurrentTrueOrderByStartDateDesc()).thenReturn(List.of(first, second));
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 101L))
        .thenReturn(Optional.of(firstSeasonIdentity));
    when(identities.findIdentity(ResourceType.LEAGUE, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 11L))
        .thenReturn(Optional.of(firstLeagueIdentity));
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 202L))
        .thenReturn(Optional.of(secondSeasonIdentity));
    when(identities.findIdentity(ResourceType.LEAGUE, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 22L))
        .thenReturn(Optional.of(secondLeagueIdentity));

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isEqualTo(2);
    assertThat(result.succeededSeasons()).isEqualTo(2);
    assertThat(result.skippedSeasons()).isZero();
    assertThat(result.failedSeasons()).isZero();
    verify(seasonMatches).sync(17L, 9001L, 101L);
    verify(seasonMatches).sync(18L, 9002L, 202L);
  }

  @Test
  void skipsSeasonWhenSofaScoreIdentityIsMissingAndContinuesOtherSeasons() {
    Season withoutMapping = season(101L, 11L, "2026/27");
    Season withMapping = season(202L, 22L, "2026");
    when(seasons.findAllByCurrentTrueOrderByStartDateDesc())
        .thenReturn(List.of(withoutMapping, withMapping));
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 101L))
        .thenReturn(Optional.empty());
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 202L))
        .thenReturn(Optional.of(identity("9002")));
    when(identities.findIdentity(ResourceType.LEAGUE, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 22L))
        .thenReturn(Optional.of(identity("18")));

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isEqualTo(2);
    assertThat(result.succeededSeasons()).isEqualTo(1);
    assertThat(result.skippedSeasons()).isEqualTo(1);
    assertThat(result.seasons())
        .extracting(SofaScoreCurrentSeasonMatchIngestionService.SeasonSyncResult::status)
        .containsExactly(
            SofaScoreCurrentSeasonMatchIngestionService.SyncStatus.SKIPPED,
            SofaScoreCurrentSeasonMatchIngestionService.SyncStatus.SUCCEEDED);
    verify(seasonMatches, never()).sync(0L, 0L, 101L);
    verify(seasonMatches).sync(18L, 9002L, 202L);
  }

  @Test
  void recordsSeasonFailureWithoutStoppingTheRemainingSeasonSyncs() {
    Season first = season(101L, 11L, "2026/27");
    Season second = season(202L, 22L, "2026");
    when(seasons.findAllByCurrentTrueOrderByStartDateDesc()).thenReturn(List.of(first, second));
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 101L))
        .thenReturn(Optional.of(identity("9001")));
    when(identities.findIdentity(ResourceType.LEAGUE, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 11L))
        .thenReturn(Optional.of(identity("17")));
    when(identities.findIdentity(ResourceType.SEASON, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 202L))
        .thenReturn(Optional.of(identity("9002")));
    when(identities.findIdentity(ResourceType.LEAGUE, com.h2football.module.identity.domain.model.Provider.SOFASCORE, 22L))
        .thenReturn(Optional.of(identity("18")));
    when(seasonMatches.sync(17L, 9001L, 101L)).thenThrow(new IllegalStateException("provider unavailable"));

    var result = service.sync();

    assertThat(result.failedSeasons()).isEqualTo(1);
    assertThat(result.succeededSeasons()).isEqualTo(1);
    verify(seasonMatches).sync(18L, 9002L, 202L);
  }

  private Season season(long seasonId, long leagueId, String name) {
    Season season = mock(Season.class);
    League league = mock(League.class);
    when(season.getId()).thenReturn(seasonId);
    when(season.getLeague()).thenReturn(league);
    when(season.getDisplayName()).thenReturn(name);
    when(league.getId()).thenReturn(leagueId);
    return season;
  }

  private ExternalIdentity identity(String externalId) {
    ExternalIdentity identity = mock(ExternalIdentity.class);
    when(identity.getExternalId()).thenReturn(externalId);
    return identity;
  }
}
