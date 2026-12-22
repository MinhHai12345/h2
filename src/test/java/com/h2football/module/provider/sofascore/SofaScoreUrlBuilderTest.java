package com.h2football.module.provider.sofascore;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class SofaScoreUrlBuilderTest {
  private final SofaScoreUrlBuilder builder = new SofaScoreUrlBuilder();

  @Test
  void buildsTournamentSeasonPageUrlFromStoredSlugsAndIds() {
    assertThat(
            builder.buildTournamentSeasonUrl(
                "england", "premier-league", "17", "96668"))
        .isEqualTo(
            "https://www.sofascore.com/football/tournament/england/premier-league/17#id:96668");
  }

  @Test
  void rejectsMissingOrInvalidSlug() {
    assertThatThrownBy(
            () -> builder.buildTournamentSeasonUrl(null, "premier-league", "17", "96668"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("categorySlug");
  }

  @Test
  void rejectsNonNumericProviderIds() {
    assertThatThrownBy(
            () -> builder.buildTournamentSeasonUrl("england", "premier-league", "17x", "96668"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("tournamentId");
  }
}
