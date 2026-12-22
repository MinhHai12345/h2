package com.h2football.module.masterdata.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.module.player.domain.model.Player;
import com.h2football.module.player.domain.model.PlayerTeamMembership;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class CanonicalRelationshipEntityTest {
  @Test
  void teamSeasonTracksParticipationStatus() {
    League league = new League("EPL", "Premier League");
    Season season =
        new Season(
            league, "2026/2027", "2026/27", LocalDate.of(2026, 8, 1), LocalDate.of(2027, 5, 31));
    TeamSeason membership = new TeamSeason(new Team("Arsenal"), season, LocalDate.of(2026, 8, 1));
    membership.updateParticipation("COMPLETED", null, LocalDate.of(2027, 5, 31));
    assertThat(membership.getParticipationStatus()).isEqualTo("COMPLETED");
    assertThat(membership.getLeftAt()).isEqualTo(LocalDate.of(2027, 5, 31));
  }

  @Test
  void playerMembershipValidatesDatesAndShirtNumber() {
    Player player = new Player("Player One", null, null, null);
    Team team = new Team("Arsenal");
    assertThatThrownBy(
            () ->
                new PlayerTeamMembership(
                    player,
                    team,
                    null,
                    100,
                    "Forward",
                    "PERMANENT",
                    LocalDate.of(2026, 1, 1),
                    null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () ->
                new PlayerTeamMembership(
                    player,
                    team,
                    null,
                    9,
                    "Forward",
                    "PERMANENT",
                    LocalDate.of(2026, 1, 2),
                    LocalDate.of(2026, 1, 1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void coachMembershipRequiresValidPeriodAndRole() {
    assertThatThrownBy(
            () ->
                new CoachTeamMembership(
                    new Coach("Coach One"),
                    new Team("Arsenal"),
                    "HEAD_COACH",
                    LocalDate.of(2026, 6, 1),
                    LocalDate.of(2026, 5, 1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void venueValidatesCoordinates() {
    Venue venue = new Venue("Emirates Stadium");
    assertThatThrownBy(
            () -> venue.updateProfile(null, null, null, null, null, 91.0, null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
