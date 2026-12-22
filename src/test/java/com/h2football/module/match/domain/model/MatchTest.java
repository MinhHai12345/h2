package com.h2football.module.match.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class MatchTest {
  @Test
  void storesAllEventResultAndMatchContextFields() {
    Match match =
        new Match(
            mock(Season.class),
            new Team("Home FC"),
            new Team("Away FC"),
            Instant.parse("2026-12-01T19:00:00Z"),
            MatchStatus.FINISHED,
            100,
            "Ended",
            1,
            "custom-id",
            "home-away",
            2,
            4,
            1,
            1,
            0,
            3,
            1,
            4,
            1,
            0,
            0,
            null,
            null,
            "Main Stadium",
            "London",
            "Referee",
            60000,
            false);

    assertThat(match.getProviderStatusCode()).isEqualTo(100);
    assertThat(match.getProviderStatusDescription()).isEqualTo("Ended");
    assertThat(match.getWinnerCode()).isEqualTo(1);
    assertThat(match.getProviderCustomId()).isEqualTo("custom-id");
    assertThat(match.getSlug()).isEqualTo("home-away");
    assertThat(match.getRound()).isEqualTo(2);
    assertThat(match.getHomeScore()).isEqualTo(4);
    assertThat(match.getAwayScore()).isEqualTo(1);
    assertThat(match.getHomeHalfTimeScore()).isEqualTo(1);
    assertThat(match.getAwayHalfTimeScore()).isZero();
    assertThat(match.getHomeSecondHalfScore()).isEqualTo(3);
    assertThat(match.getAwaySecondHalfScore()).isEqualTo(1);
    assertThat(match.getHomeNormalTimeScore()).isEqualTo(4);
    assertThat(match.getAwayNormalTimeScore()).isEqualTo(1);
    assertThat(match.getVenueName()).isEqualTo("Main Stadium");
    assertThat(match.getRefereeName()).isEqualTo("Referee");
    assertThat(match.getAttendance()).isEqualTo(60000);
    assertThat(match.getNeutralVenue()).isFalse();
  }

  @Test
  void keepsPreviouslyKnownValuesWhenProviderSnapshotOmitsThem() {
    Match match =
        new Match(
            mock(Season.class),
            new Team("Home FC"),
            new Team("Away FC"),
            Instant.parse("2026-12-01T19:00:00Z"),
            MatchStatus.FINISHED,
            100,
            "Ended",
            1,
            "custom-id",
            "home-away",
            2,
            4,
            1,
            1,
            0,
            3,
            1,
            4,
            1,
            0,
            0,
            4,
            3,
            "Main Stadium",
            "London",
            "Referee",
            60000,
            true);

    match.updateSnapshot(
        Instant.parse("2026-12-01T19:00:00Z"),
        MatchStatus.UNKNOWN,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);

    assertThat(match.getStatus()).isEqualTo(MatchStatus.FINISHED);
    assertThat(match.getHomeScore()).isEqualTo(4);
    assertThat(match.getAwayScore()).isEqualTo(1);
    assertThat(match.getWinnerCode()).isEqualTo(1);
    assertThat(match.getRound()).isEqualTo(2);
    assertThat(match.getVenueName()).isEqualTo("Main Stadium");
    assertThat(match.getNeutralVenue()).isTrue();
  }

  @Test
  void doesNotRegressFinishedResultWhenProviderReturnsAnOlderPreMatchSnapshot() {
    Match match =
        new Match(
            mock(Season.class),
            new Team("Home FC"),
            new Team("Away FC"),
            Instant.parse("2026-12-01T19:00:00Z"),
            MatchStatus.FINISHED,
            100,
            "Ended",
            1,
            "custom-id",
            "home-away",
            2,
            4,
            1,
            1,
            0,
            3,
            1,
            4,
            1,
            0,
            0,
            null,
            null,
            "Main Stadium",
            "London",
            "Referee",
            60000,
            false);

    match.updateSnapshot(
        Instant.parse("2026-12-01T19:00:00Z"),
        MatchStatus.NOT_STARTED,
        0,
        "Not started",
        0,
        null,
        null,
        null,
        0,
        0,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);

    assertThat(match.getStatus()).isEqualTo(MatchStatus.FINISHED);
    assertThat(match.getProviderStatusCode()).isEqualTo(100);
    assertThat(match.getProviderStatusDescription()).isEqualTo("Ended");
    assertThat(match.getHomeScore()).isEqualTo(4);
    assertThat(match.getAwayScore()).isEqualTo(1);
    assertThat(match.getWinnerCode()).isEqualTo(1);
  }

  @Test
  void acceptsCorrectedScoreWhenProviderStillReportsFinished() {
    Match match =
        new Match(
            mock(Season.class),
            new Team("Home FC"),
            new Team("Away FC"),
            Instant.parse("2026-12-01T19:00:00Z"),
            MatchStatus.FINISHED,
            null,
            null,
            null,
            null,
            null,
            null,
            2,
            1,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);

    match.updateSnapshot(
        Instant.parse("2026-12-01T19:00:00Z"),
        MatchStatus.FINISHED,
        null,
        null,
        1,
        null,
        null,
        null,
        3,
        1,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null,
        null);

    assertThat(match.getHomeScore()).isEqualTo(3);
    assertThat(match.getAwayScore()).isEqualTo(1);
    assertThat(match.getWinnerCode()).isEqualTo(1);
  }

  @Test
  void allowsNullNeutralVenueWhenProviderDoesNotSupplyIt() {
    Match match =
        new Match(
            mock(Season.class),
            new Team("Home FC"),
            new Team("Away FC"),
            Instant.parse("2026-12-01T19:00:00Z"),
            MatchStatus.NOT_STARTED,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null);

    assertThat(match.getNeutralVenue()).isNull();
    assertThat(match.isNeutralVenue()).isFalse();
  }

  @Test
  void rejectsNegativeScoresAndAttendance() {
    assertThatThrownBy(
            () ->
                new Match(
                    mock(Season.class),
                    new Team("Home FC"),
                    new Team("Away FC"),
                    Instant.parse("2026-12-01T19:00:00Z"),
                    MatchStatus.FINISHED,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    -1,
                    0,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("homeScore");

    assertThatThrownBy(
            () ->
                new Match(
                    mock(Season.class),
                    new Team("Home FC"),
                    new Team("Away FC"),
                    Instant.parse("2026-12-01T19:00:00Z"),
                    MatchStatus.FINISHED,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    0,
                    0,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    -1,
                    null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("attendance");
  }
}
