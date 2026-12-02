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
  void storesScoreByPeriodAndMatchContext() {
    Match match = new Match(
        mock(Season.class), mock(Team.class), mock(Team.class),
        Instant.parse("2026-12-01T19:00:00Z"), MatchStatus.FINISHED,
        2, 1, 1, 0, 0, 0, null, null,
        "Round 10", "League stage", null, "Main Stadium", "London",
        "Referee", 60000, false);

    assertThat(match.getHomeScore()).isEqualTo(2);
    assertThat(match.getAwayScore()).isEqualTo(1);
    assertThat(match.getHomeHalfTimeScore()).isEqualTo(1);
    assertThat(match.getAwayHalfTimeScore()).isZero();
    assertThat(match.getVenueName()).isEqualTo("Main Stadium");
    assertThat(match.getRefereeName()).isEqualTo("Referee");
    assertThat(match.getAttendance()).isEqualTo(60000);
  }

  @Test
  void rejectsNegativeScoresAndAttendance() {
    assertThatThrownBy(() -> new Match(
        mock(Season.class), mock(Team.class), mock(Team.class),
        Instant.parse("2026-12-01T19:00:00Z"), MatchStatus.FINISHED,
        -1, 0, null, null, null, null, null, null,
        null, null, null, null, null, null, null, false))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("homeScore");

    assertThatThrownBy(() -> new Match(
        mock(Season.class), mock(Team.class), mock(Team.class),
        Instant.parse("2026-12-01T19:00:00Z"), MatchStatus.FINISHED,
        0, 0, null, null, null, null, null, null,
        null, null, null, null, null, null, -1, false))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("attendance");
  }
}
