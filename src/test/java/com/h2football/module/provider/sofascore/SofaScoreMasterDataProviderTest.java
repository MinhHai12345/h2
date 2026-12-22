package com.h2football.module.provider.sofascore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.provider.sofascore.client.SofaScoreClient;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.mapper.SofaScoreMasterDataMapper;
import com.h2football.module.provider.sofascore.mapper.SofaScoreStandingMapper;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataProviderTest {
  private SofaScoreClient client;
  private SofaScoreMasterDataProvider provider;

  @BeforeEach
  void setUp() {
    client = mock(SofaScoreClient.class);
    var masterDataMapper = new SofaScoreMasterDataMapper();
    provider =
        new SofaScoreMasterDataProvider(
            client, masterDataMapper, new SofaScoreStandingMapper(masterDataMapper));
  }

  @Test
  void discoversUniqueTeamsFromEventsWhenStandingsAreUnavailable() {
    when(client.fetchStandings(17L, 52186L, "england", "premier-league")).thenReturn(List.of());
    when(client.fetchEvents(17L, 52186L, "england", "premier-league", SofaScoreEventWindow.LAST, 0))
        .thenReturn(
            List.of(
                event(100L, team(1L, "Alpha FC"), team(2L, "Beta FC")),
                event(101L, team(1L, "Alpha FC"), team(3L, "Gamma FC"))));
    when(client.fetchEvents(17L, 52186L, "england", "premier-league", SofaScoreEventWindow.LAST, 1))
        .thenReturn(List.of());
    when(client.fetchEvents(17L, 52186L, "england", "premier-league", SofaScoreEventWindow.NEXT, 0))
        .thenReturn(List.of());

    var result = provider.fetchTeams(17L, 52186L, "england", "premier-league");

    assertThat(result).extracting("externalId").containsExactly("1", "2", "3");
    assertThat(result).extracting("name").containsExactly("Alpha FC", "Beta FC", "Gamma FC");
    verify(client)
        .fetchEvents(17L, 52186L, "england", "premier-league", SofaScoreEventWindow.LAST, 1);
    verify(client)
        .fetchEvents(17L, 52186L, "england", "premier-league", SofaScoreEventWindow.NEXT, 0);
  }

  @Test
  void keepsStandingsAsPrimarySourceWithoutFetchingEvents() {
    when(client.fetchStandings(17L, 52186L, "england", "premier-league"))
        .thenReturn(
            List.of(
                new SofaScoreDtos.StandingGroup(
                    7L,
                    "total",
                    "Overall",
                    List.of(
                        new SofaScoreDtos.StandingRow(team(10L, "Delta FC")),
                        new SofaScoreDtos.StandingRow(team(11L, "Epsilon FC"))))));

    var result = provider.fetchTeams(17L, 52186L, "england", "premier-league");

    assertThat(result).extracting("externalId").containsExactly("10", "11");
    verify(client).fetchStandings(17L, 52186L, "england", "premier-league");
    org.mockito.Mockito.verifyNoMoreInteractions(client);
  }

  @Test
  void mapsStandingsRowsForSeasonPersistence() {
    when(client.fetchStandings(17L, 96668L, "england", "premier-league"))
        .thenReturn(
            List.of(
                new SofaScoreDtos.StandingGroup(
                    280504L,
                    "total",
                    "Premier League 26/27",
                    List.of(
                        new SofaScoreDtos.StandingRow(
                            1,
                            team(17L, "Manchester City"),
                            9,
                            8,
                            0,
                            1,
                            20,
                            5,
                            24,
                            new SofaScoreDtos.Promotion("Champions League", 1L))))));

    var result = provider.fetchStandings(17L, 96668L, "england", "premier-league");

    assertThat(result).hasSize(1);
    assertThat(result.get(0).externalTeamId()).isEqualTo("17");
    assertThat(result.get(0).position()).isEqualTo(1);
    assertThat(result.get(0).points()).isEqualTo(24);
  }

  private SofaScoreDtos.Event event(long id, SofaScoreDtos.Team home, SofaScoreDtos.Team away) {
    return new SofaScoreDtos.Event(id, null, home, away, null, null, null, null);
  }

  private SofaScoreDtos.Team team(long id, String name) {
    return new SofaScoreDtos.Team(id, name, null, null);
  }
}
