package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import com.h2football.module.provider.sofascore.model.SofaScoreEventWindow;
import org.junit.jupiter.api.Test;

class SofaScorePageSpecsTest {
  @Test
  void bindsCataloguePageToItsStaticAndDynamicEndpoints() {
    var spec = SofaScorePageSpecs.leagueCatalogue("https://www.sofascore.com/", "vn");
    assertThat(spec.loadPageUrl()).isEqualTo("https://www.sofascore.com/football");
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/config/top-unique-tournaments/VN/football"))
        .isTrue();
    var pattern =
        spec.endpoints().stream().filter(SofaScoreEndpointSpec::dynamic).findFirst().orElseThrow();
    assertThat(
            pattern.captureLong("https://www.sofascore.com/api/v1/unique-tournament/17/seasons", 1))
        .isEqualTo(17L);
  }

  @Test
  void bindsSeasonMetadataToCanonicalTournamentPage() {
    var spec =
        SofaScorePageSpecs.seasons("https://www.sofascore.com/", 17, "england", "premier-league");

    assertThat(spec.loadPageUrl())
        .isEqualTo("https://www.sofascore.com/football/tournament/england/premier-league/17");
    assertThat(
            spec.requiredEndpoint()
                .matches("https://www.sofascore.com/api/v1/unique-tournament/17/seasons"))
        .isTrue();
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.seasons("https://www.sofascore.com", 17, null, "premier-league"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("categorySlug");
  }

  @Test
  void bindsEventPageToRequestedWindowAndPage() {
    var spec =
        SofaScorePageSpecs.events(
            "https://www.sofascore",
            17,
            52186,
            "england",
            "premier-league",
            SofaScoreEventWindow.NEXT,
            2);
    assertThat(spec.loadPageUrl())
        .isEqualTo("https://www.sofascore/football/tournament/england/premier-league/17#id:52186");
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/unique-tournament/17/season/52186/events/next/2"))
        .isTrue();
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/unique-tournament/17/season/52186/events/last/2"))
        .isFalse();
  }

  @Test
  void buildsSeasonRoundsEndpoint() {
    var spec =
        SofaScorePageSpecs.tournamentRounds(
            "https://www.sofascore.com", 17, 96668, "england", "premier-league");
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/unique-tournament/17/season/96668/rounds"))
        .isTrue();
  }

  @Test
  void buildsRoundEventsEndpointAndPreservesCupRoundMetadata() {
    var round =
        new SofaScoreDtos.TournamentRound(
            1, "Qualification Round 1", "qualification-round-1", "Qualification");
    var spec =
        SofaScorePageSpecs.eventsByRound(
            "https://www.sofascore.com", 17, 96668, "england", "premier-league", round, 2);
    assertThat(spec.requiredEndpoint().matcher())
        .isEqualTo(
            "/api/v1/unique-tournament/17/season/96668/events/round/1?page=2&slug=qualification-round-1&prefix=Qualification");
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/unique-tournament/17/season/96668/events/round/1?page=2&slug=qualification-round-1&prefix=Qualification"))
        .isTrue();
  }

  @Test
  void buildsPlainRoundWithoutCupMetadata() {
    var round = new SofaScoreDtos.TournamentRound(13, "Round 13", null, null);
    assertThat(SofaScorePageSpecs.roundQuery(round, 0)).isEqualTo("?page=0");
  }

  @Test
  void bindsEventAndTeamPagesToTheirOwnApiResources() {
    var event = SofaScorePageSpecs.eventDetails("https://www.sofascore.com", 123L, "statistics");
    assertThat(event.loadPageUrl()).isEqualTo("https://www.sofascore.com/football/match/123");
    assertThat(
            event
                .requiredEndpoint()
                .matches("https://www.sofascore.com/api/v1/event/123/statistics"))
        .isTrue();

    var team = SofaScorePageSpecs.teamPlayers("https://www.sofascore.com", 17L);
    assertThat(team.loadPageUrl()).isEqualTo("https://www.sofascore.com/football/team/17");
    assertThat(team.requiredEndpoint().matches("https://www.sofascore.com/api/v1/team/17/players"))
        .isTrue();
  }

  @Test
  void createsEventDetailEndpointPaths() {
    assertThat(SofaScorePageSpecs.eventStatisticsEndpoint(123L))
        .isEqualTo("/api/v1/event/123/statistics");
    assertThat(SofaScorePageSpecs.eventLineupsEndpoint(123L))
        .isEqualTo("/api/v1/event/123/lineups");
    assertThat(SofaScorePageSpecs.eventIncidentsEndpoint(123L))
        .isEqualTo("/api/v1/event/123/incidents");
  }

  @Test
  void createsTeamPlayersEndpoint() {
    assertThat(SofaScorePageSpecs.teamPlayersEndpoint(17L)).isEqualTo("/api/v1/team/17/players");
    assertThatThrownBy(() -> SofaScorePageSpecs.teamPlayersEndpoint(0L))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void bindsStandingsPageToCanonicalTournamentSlugPathAndSeasonFragment() {
    var spec =
        SofaScorePageSpecs.standings(
            "https://www.sofascore.com/", 17, 96668, "england", "premier-league");
    assertThat(spec.loadPageUrl())
        .isEqualTo(
            "https://www.sofascore.com/football/tournament/england/premier-league/17#id:96668");
    assertThat(
            spec.requiredEndpoint()
                .matches(
                    "https://www.sofascore.com/api/v1/unique-tournament/17/season/96668/standings/total"))
        .isTrue();
  }

  @Test
  void rejectsMissingOrInvalidTournamentSlugs() {
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.standings(
                    "https://www.sofascore.com", 17, 96668, null, "premier-league"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("categorySlug");
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.standings(
                    "https://www.sofascore.com", 17, 96668, "england", "Premier League"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("tournamentSlug");
  }

  @Test
  void rejectsInvalidTournamentOrSeasonIdsAndNegativePage() {
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.standings(
                    "https://www.sofascore.com", 0, 10, "england", "premier-league"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.events(
                    "https://www.sofascore.com",
                    17,
                    10,
                    "england",
                    "premier-league",
                    SofaScoreEventWindow.LAST,
                    -1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> SofaScorePageSpecs.eventIncidentsEndpoint(0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                SofaScorePageSpecs.eventsByRound(
                    "https://www.sofascore.com",
                    17,
                    10,
                    "england",
                    "premier-league",
                    new SofaScoreDtos.TournamentRound(0, null, null),
                    0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
