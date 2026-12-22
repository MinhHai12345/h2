package com.h2football.module.provider.sofascore.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.module.provider.sofascore.dto.SofaScoreDtos;
import org.junit.jupiter.api.Test;

class SofaScoreMasterDataMapperTest {
  private final SofaScoreMasterDataMapper mapper = new SofaScoreMasterDataMapper();

  @Test
  void mapsSeasonLabelsToCanonicalStartYear() {
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("2025/2026")).isEqualTo("2025");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("26/27")).isEqualTo("2026");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("2024")).isEqualTo("2024");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("1999/2000")).isEqualTo("1999");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("49/50")).isEqualTo("2049");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("50/51")).isEqualTo("1950");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("Champions League 99/00"))
        .isEqualTo("1999");
    assertThat(SofaScoreMasterDataMapper.canonicalStartYear("unknown")).isNull();
  }

  @Test
  void mapsTournamentSlugAndCategorySlug() {
    var tournament =
        new SofaScoreDtos.Tournament(
            17L, "Premier League", "premier-league", new SofaScoreDtos.Category("england"));
    var snapshot =
        mapper.toLeagueSnapshot(
            tournament,
            java.util.List.of(new SofaScoreDtos.Season(101L, "2025/2026", "2025", true)));

    assertThat(snapshot.externalId()).isEqualTo("17");
    assertThat(snapshot.name()).isEqualTo("Premier League");
    assertThat(snapshot.slug()).isEqualTo("premier-league");
    assertThat(snapshot.categorySlug()).isEqualTo("england");
    assertThat(snapshot.logoUrl())
        .isEqualTo("https://img.sofascore.com/api/v1/unique-tournament/17/image");
    assertThat(snapshot.seasons()).hasSize(1);
    assertThat(snapshot.seasons().get(0).seasonCode()).isEqualTo("2025");
  }

  @Test
  void mapsTournamentWithoutOptionalCategoryMetadata() {
    var snapshot =
        mapper.toLeagueSnapshot(
            new SofaScoreDtos.Tournament(17L, "Premier League", "premier-league"),
            java.util.List.of());

    assertThat(snapshot.slug()).isEqualTo("premier-league");
    assertThat(snapshot.categorySlug()).isNull();
  }

  @Test
  void mapsTeamWithoutCountryMetadata() {
    var snapshot =
        mapper.toTeamSnapshot(new SofaScoreDtos.Team(10L, "Arsenal", "arsenal", "Arsenal"));
    assertThat(snapshot.externalId()).isEqualTo("10");
    assertThat(snapshot.name()).isEqualTo("Arsenal");
    assertThat(snapshot.shortName()).isEqualTo("Arsenal");
    assertThat(snapshot.slug()).isEqualTo("arsenal");
    assertThat(snapshot.logoUrl())
        .isEqualTo("https://img.sofascore.com/api/v1/team/10/image");
  }

  @Test
  void rejectsSeasonWithoutUsableYear() {
    assertThat(mapper.toSeasonSnapshot(new SofaScoreDtos.Season(1L, "Unknown", null, false)))
        .isNull();
  }

  @Test
  void mapsHistoricalSeasonLabelWhenProviderYearIsMissing() {
    var snapshot =
        mapper.toSeasonSnapshot(
            new SofaScoreDtos.Season(52186L, "Champions League 99/00", null, false));

    assertThat(snapshot).isNotNull();
    assertThat(snapshot.seasonCode()).isEqualTo("1999");
    assertThat(snapshot.displayName()).isEqualTo("Champions League 99/00");
  }

  @Test
  void mapsPlayerRosterShirtNumberAndPhotoUrl() {
    var snapshot =
        mapper.toPlayerSnapshot(
            new SofaScoreDtos.PlayerProfile(101L, "Player One", "P. One", "player-one", "F", "9"));

    assertThat(snapshot.externalId()).isEqualTo("101");
    assertThat(snapshot.position()).isEqualTo("F");
    assertThat(snapshot.shirtNumber()).isEqualTo(9);
    assertThat(snapshot.photoUrl())
        .isEqualTo("https://img.sofascore.com/api/v1/player/101/image");
  }

  @Test
  void ignoresInvalidPlayerShirtNumbers() {
    var snapshot =
        mapper.toPlayerSnapshot(
            new SofaScoreDtos.PlayerProfile(101L, "Player One", "P. One", "player-one", "F", "0"));

    assertThat(snapshot.shirtNumber()).isNull();
  }

  @Test
  void mapsAvailablePlayerBiographicalDetails() {
    var snapshot =
        mapper.toPlayerSnapshot(
            new SofaScoreDtos.PlayerProfile(
                101L,
                "Player One",
                "P. One",
                "player-one",
                "F",
                "9",
                "Player",
                "One",
                946684800L,
                182,
                75,
                "Right",
                new SofaScoreDtos.Country("PT", "Portugal")));

    assertThat(snapshot.firstName()).isEqualTo("Player");
    assertThat(snapshot.lastName()).isEqualTo("One");
    assertThat(snapshot.dateOfBirth()).isEqualTo(java.time.LocalDate.of(2000, 1, 1));
    assertThat(snapshot.heightCm()).isEqualTo(182);
    assertThat(snapshot.weightKg()).isEqualByComparingTo("75");
    assertThat(snapshot.preferredFoot()).isEqualTo("Right");
    assertThat(snapshot.nationality()).isEqualTo("Portugal");
  }
}
