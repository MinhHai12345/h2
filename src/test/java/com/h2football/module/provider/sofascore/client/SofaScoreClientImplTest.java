package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.h2football.module.provider.sofascore.SofaScoreProperties;
import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreClientImplTest {
  private SofaScoreApiClient apiClient;
  private SofaScoreSession session;
  private SofaScoreClientImpl client;

  @BeforeEach
  void setUp() {
    apiClient = mock(SofaScoreApiClient.class);
    session = mock(SofaScoreSession.class);
    SofaScoreProperties properties = new SofaScoreProperties();
    properties.setRegion("EN");
    when(apiClient.getSession()).thenReturn(session);
    client = new SofaScoreClientImpl(apiClient, properties);
  }

  @Test
  void fetchLeagueCatalogueLoadsFootballPageBeforeCallingApi() {
    var catalogue =
        new SofaScoreDtos.TournamentCatalogue(
            List.of(
                new SofaScoreDtos.Tournament(
                    17L,
                    "Premier League",
                    "premier-league",
                    new SofaScoreDtos.Category("england"))));
    when(apiClient.fetch(
            eq(session),
            any(SofaScorePageSpec.class),
            eq("/api/v1/config/top-unique-tournaments/EN/football"),
            eq(SofaScoreDtos.TournamentCatalogue.class)))
        .thenReturn(catalogue);

    var result = client.fetchLeagueCatalogue(List.of());

    assertThat(result.tournaments()).hasSize(1);
    assertThat(result.seasonsByTournamentId()).isEmpty();
    verify(apiClient)
        .fetch(
            eq(session),
            argThat(spec -> spec.loadPageUrl().endsWith("/football")),
            eq("/api/v1/config/top-unique-tournaments/EN/football"),
            eq(SofaScoreDtos.TournamentCatalogue.class));
    verify(session, never()).prepare(any());
  }

  @Test
  void fetchSeasonsNavigatesBeforeFetchingSeasonMetadata() {
    when(apiClient.fetch(
            eq(session),
            any(SofaScorePageSpec.class),
            eq("/api/v1/unique-tournament/17/seasons"),
            eq(SofaScoreDtos.SeasonsResponse.class)))
        .thenReturn(new SofaScoreDtos.SeasonsResponse(List.of()));

    assertThat(client.fetchSeasons(17L, "england", "premier-league")).isEmpty();

    verify(apiClient)
        .fetch(
            eq(session),
            argThat(
                spec ->
                    spec.loadPageUrl()
                        .equals(
                            "https://www.sofascore.com/football/tournament/england/premier-league/17")),
            eq("/api/v1/unique-tournament/17/seasons"),
            eq(SofaScoreDtos.SeasonsResponse.class));
  }

  @Test
  void fetchStandingsLoadsCanonicalTournamentSeasonPageBeforeApiRequest() {
    when(apiClient.fetch(
            eq(session),
            any(SofaScorePageSpec.class),
            eq("/api/v1/unique-tournament/17/season/52186/standings/total"),
            eq(SofaScoreDtos.StandingsResponse.class)))
        .thenReturn(new SofaScoreDtos.StandingsResponse(List.of()));

    assertThat(client.fetchStandings(17L, 52186L, "england", "premier-league")).isEmpty();

    verify(apiClient)
        .fetch(
            eq(session),
            argThat(
                spec ->
                    spec.loadPageUrl()
                        .equals(
                            "https://www.sofascore.com/football/tournament/england/premier-league/17#id:52186")),
            eq("/api/v1/unique-tournament/17/season/52186/standings/total"),
            eq(SofaScoreDtos.StandingsResponse.class));
  }
}
