package com.h2football.module.masterdata.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.player.domain.model.Player;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CanonicalMasterDataEntityTest {
  @Test
  void leagueProfilePreservesExistingValuesWhenIncomingOptionalValuesAreMissing() {
    League league = new League("EPL", "Premier League");
    league.updateProfile(
        "Premier League",
        "PL",
        "Premier League",
        "premier-league",
        "https://example.test/epl.png",
        null,
        "LEAGUE",
        "MALE",
        "SENIOR",
        1,
        1992,
        true);

    league.updateProfile(null, null, null, null, null, null, null, null, null, null, null, null);

    assertThat(league.getSlug()).isEqualTo("premier-league");
    assertThat(league.getShortName()).isEqualTo("PL");
    assertThat(league.getTier()).isEqualTo(1);
  }

  @Test
  void seasonRejectsInvalidDateRangeAndUnsupportedLifecycle() {
    League league = new League("EPL", "Premier League");
    assertThatThrownBy(
            () ->
                new Season(
                    league,
                    "2026/2027",
                    "2026/27",
                    LocalDate.of(2027, 7, 1),
                    LocalDate.of(2027, 6, 30)))
        .isInstanceOf(IllegalArgumentException.class);

    Season season =
        new Season(
            league,
            "2026/2027",
            "2026/27",
            LocalDate.of(2026, 8, 1),
            LocalDate.of(2027, 5, 31));
    assertThatThrownBy(() -> season.updateLifecycle("UNKNOWN", true))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void teamProfileDoesNotEraseExistingLogoWhenProviderOmitsIt() {
    Team team = new Team("Arsenal");
    team.updateProfile(
        null, "ARS", "Arsenal", "Arsenal FC", "arsenal", "ARS", "https://example.test/ars.png",
        "CLUB", "MALE", 1886, null, null, null, null, true);
    team.updateProfile(
        null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);

    assertThat(team.getLogoUrl()).isEqualTo("https://example.test/ars.png");
    assertThat(team.getCode()).isEqualTo("ARS");
  }

  @Test
  void playerDetailsValidatePhysicalMeasurementsAndPreserveKnownProfile() {
    Player player = new Player("Bukayo Saka", "B. Saka", "bukayo-saka", "RW");
    player.updateDetails(
        "Bukayo",
        "Saka",
        null,
        LocalDate.of(2001, 9, 5),
        178,
        BigDecimal.valueOf(72),
        "LEFT",
        "RIGHT_WINGER",
        null,
        null,
        true);
    player.updateDetails(null, null, null, null, null, null, null, null, null, null, null);

    assertThat(player.getPrimaryPosition()).isEqualTo("RIGHT_WINGER");
    assertThat(player.getHeightCm()).isEqualTo(178);
    assertThat(player.getPreferredFoot()).isEqualTo("LEFT");
    assertThatThrownBy(
            () ->
                player.updateDetails(
                    null,
                    null,
                    null,
                    null,
                    20,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
