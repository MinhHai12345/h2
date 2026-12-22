package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.masterdata.application.SeasonApplicationService;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.match.application.MatchApplicationService;
import com.h2football.module.match.domain.model.Match;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreCurrentSeasonMatchDetailIngestionServiceTest {
  private SeasonApplicationService seasons;
  private MatchApplicationService matches;
  private ExternalIdentityService identities;
  private SofaScoreMatchDetailIngestionService details;
  private SofaScoreCurrentSeasonMatchDetailIngestionService service;

  @BeforeEach
  void setUp() {
    seasons = mock(SeasonApplicationService.class);
    matches = mock(MatchApplicationService.class);
    identities = mock(ExternalIdentityService.class);
    details = mock(SofaScoreMatchDetailIngestionService.class);
    when(details.sync(anySet()))
        .thenReturn(SofaScoreMatchDetailIngestionService.DetailSyncResult.empty());
    service =
        new SofaScoreCurrentSeasonMatchDetailIngestionService(
            seasons, matches, identities, details);
  }

  @Test
  void shouldDiscoverCurrentSeasonEventsFromCanonicalMatchMappings() {
    Season season = mock(Season.class);
    Match first = mock(Match.class);
    Match second = mock(Match.class);
    when(season.getId()).thenReturn(10L);
    when(first.getId()).thenReturn(100L);
    when(second.getId()).thenReturn(200L);
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of(season));
    when(matches.findBySeason(10L)).thenReturn(List.of(first, second));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 100L))
        .thenReturn(Optional.of("9001"));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 200L))
        .thenReturn(Optional.of("9002"));

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isEqualTo(1);
    assertThat(result.discoveredMatches()).isEqualTo(2);
    assertThat(result.mappedEvents()).isEqualTo(2);
    assertThat(result.missingProviderMappings()).isZero();
    assertThat(result.seasons())
        .singleElement()
        .satisfies(
            item -> {
              assertThat(item.canonicalSeasonId()).isEqualTo(10L);
              assertThat(item.mappedMatches()).isEqualTo(2);
            });
    verify(details).sync(Set.of(9001L, 9002L));
  }

  @Test
  void shouldSkipMatchesWithoutSofaScoreIdentityAndStillSyncMappedMatches() {
    Season season = mock(Season.class);
    Match mapped = mock(Match.class);
    Match unmapped = mock(Match.class);
    when(season.getId()).thenReturn(10L);
    when(mapped.getId()).thenReturn(100L);
    when(unmapped.getId()).thenReturn(200L);
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of(season));
    when(matches.findBySeason(10L)).thenReturn(List.of(mapped, unmapped));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 100L))
        .thenReturn(Optional.of("9001"));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 200L))
        .thenReturn(Optional.empty());

    var result = service.sync();

    assertThat(result.discoveredMatches()).isEqualTo(2);
    assertThat(result.mappedEvents()).isEqualTo(1);
    assertThat(result.missingProviderMappings()).isEqualTo(1);
    verify(details).sync(Set.of(9001L));
  }

  @Test
  void shouldReturnEmptyResultWhenThereAreNoCurrentSeasons() {
    when(seasons.findCurrentForActiveLeagues()).thenReturn(List.of());

    var result = service.sync();

    assertThat(result.totalCurrentSeasons()).isZero();
    assertThat(result.discoveredMatches()).isZero();
    assertThat(result.mappedEvents()).isZero();
    verify(matches, never()).findBySeason(org.mockito.ArgumentMatchers.anyLong());
    verify(details).sync(Set.of());
  }
}
