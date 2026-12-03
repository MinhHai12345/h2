package com.h2football.module.player.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.player.domain.model.Player;
import com.h2football.module.player.domain.model.PlayerTeamMembership;
import com.h2football.module.player.domain.repository.PlayerRepository;
import com.h2football.module.player.domain.repository.PlayerTeamMembershipRepository;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class PlayerTeamMembershipApplicationServiceTest {
  private final PlayerRepository players = mock(PlayerRepository.class);
  private final TeamRepository teams = mock(TeamRepository.class);
  private final SeasonRepository seasons = mock(SeasonRepository.class);
  private final PlayerTeamMembershipRepository memberships =
      mock(PlayerTeamMembershipRepository.class);
  private final PlayerTeamMembershipApplicationService service =
      new PlayerTeamMembershipApplicationService(players, teams, seasons, memberships);

  @Test
  void createsSeasonScopedMembershipFromRosterSnapshot() {
    Player player = mock(Player.class);
    Team team = mock(Team.class);
    Season season = mock(Season.class);
    when(season.getStartDate()).thenReturn(LocalDate.of(2026, 7, 1));
    when(players.findById(11L)).thenReturn(Optional.of(player));
    when(teams.findById(22L)).thenReturn(Optional.of(team));
    when(seasons.findById(33L)).thenReturn(Optional.of(season));
    when(memberships.findFirstByPlayerIdAndTeamIdAndSeasonIdAndCurrentTrue(11L, 22L, 33L))
        .thenReturn(Optional.empty());
    when(memberships.findAllByPlayerIdAndTeamIdAndSeasonIdOrderByStartDateDesc(11L, 22L, 33L))
        .thenReturn(java.util.List.of());
    when(memberships.save(any(PlayerTeamMembership.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    PlayerTeamMembership result =
        service.upsertRosterMembership(11L, 22L, 33L, 9, "Forward");

    assertThat(result.getShirtNumber()).isEqualTo(9);
    assertThat(result.getPosition()).isEqualTo("Forward");
    assertThat(result.getStartDate()).isEqualTo(LocalDate.of(2026, 7, 1));
    assertThat(result.getSeason()).isSameAs(season);
    verify(memberships).save(any(PlayerTeamMembership.class));
  }

  @Test
  void updatesExistingMembershipInsteadOfCreatingDuplicateRows() {
    Player player = mock(Player.class);
    Team team = mock(Team.class);
    Season season = mock(Season.class);
    PlayerTeamMembership existing =
        new PlayerTeamMembership(
            player, team, season, 8, "Midfielder", "PERMANENT",
            LocalDate.of(2026, 7, 1), null);
    when(players.findById(11L)).thenReturn(Optional.of(player));
    when(teams.findById(22L)).thenReturn(Optional.of(team));
    when(seasons.findById(33L)).thenReturn(Optional.of(season));
    when(memberships.findFirstByPlayerIdAndTeamIdAndSeasonIdAndCurrentTrue(11L, 22L, 33L))
        .thenReturn(Optional.of(existing));

    PlayerTeamMembership result =
        service.upsertRosterMembership(11L, 22L, 33L, 10, "Forward");

    assertThat(result).isSameAs(existing);
    assertThat(result.getShirtNumber()).isEqualTo(10);
    assertThat(result.getPosition()).isEqualTo("Forward");
    verify(memberships, never()).save(any());
  }

  @Test
  void closesMembershipWhenPlayerDisappearsFromACompleteRosterSnapshot() {
    Player player = mock(Player.class);
    Team team = mock(Team.class);
    Season season = mock(Season.class);
    when(player.getId()).thenReturn(11L);
    PlayerTeamMembership existing =
        new PlayerTeamMembership(
            player, team, season, 8, "Midfielder", "PERMANENT",
            LocalDate.of(2026, 7, 1), null);
    when(memberships.findAllByTeamIdAndSeasonId(22L, 33L))
        .thenReturn(java.util.List.of(existing));
    LocalDate observedAt = LocalDate.of(2026, 12, 3);

    int closed = service.reconcileRoster(22L, 33L, java.util.Set.of(99L), observedAt);

    assertThat(closed).isEqualTo(1);
    assertThat(existing.isCurrent()).isFalse();
    assertThat(existing.getEndDate()).isEqualTo(observedAt);
  }
}
