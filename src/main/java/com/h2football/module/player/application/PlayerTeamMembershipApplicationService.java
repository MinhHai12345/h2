package com.h2football.module.player.application;

import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.player.domain.model.Player;
import com.h2football.module.player.domain.model.PlayerTeamMembership;
import com.h2football.module.player.domain.repository.PlayerRepository;
import com.h2football.module.player.domain.repository.PlayerTeamMembershipRepository;
import java.time.LocalDate;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class PlayerTeamMembershipApplicationService {
  private final PlayerRepository players;
  private final TeamRepository teams;
  private final SeasonRepository seasons;
  private final PlayerTeamMembershipRepository memberships;

  public PlayerTeamMembershipApplicationService(
      PlayerRepository players,
      TeamRepository teams,
      SeasonRepository seasons,
      PlayerTeamMembershipRepository memberships) {
    this.players = players;
    this.teams = teams;
    this.seasons = seasons;
    this.memberships = memberships;
  }

  public PlayerTeamMembership upsertRosterMembership(
      Long playerId, Long teamId, Long seasonId, Integer shirtNumber, String position) {
    if (playerId == null || teamId == null || seasonId == null)
      throw new IllegalArgumentException("playerId, teamId and seasonId are required");

    Player player =
        players
            .findById(playerId)
            .orElseThrow(() -> new IllegalStateException("Player not found: " + playerId));
    Team team =
        teams
            .findById(teamId)
            .orElseThrow(() -> new IllegalStateException("Team not found: " + teamId));
    Season season =
        seasons
            .findById(seasonId)
            .orElseThrow(() -> new IllegalStateException("Season not found: " + seasonId));

    var currentMembership =
        memberships.findFirstByPlayerIdAndTeamIdAndSeasonIdAndCurrentTrue(
            playerId, teamId, seasonId);
    if (currentMembership.isPresent()) {
      PlayerTeamMembership existing = currentMembership.get();
      existing.updateRosterSnapshot(shirtNumber, position);
      return existing;
    }

    boolean hasPreviousMembership =
        !memberships
            .findAllByPlayerIdAndTeamIdAndSeasonIdOrderByStartDateDesc(playerId, teamId, seasonId)
            .isEmpty();
    LocalDate startDate =
        hasPreviousMembership || season.getStartDate() == null
            ? LocalDate.now()
            : season.getStartDate();
    return memberships.save(
        new PlayerTeamMembership(
            player, team, season, shirtNumber, position, "PERMANENT", startDate, null));
  }

  public int reconcileRoster(
      Long teamId, Long seasonId, Set<Long> activePlayerIds, LocalDate observedAt) {
    if (teamId == null || seasonId == null || activePlayerIds == null || observedAt == null)
      throw new IllegalArgumentException(
          "teamId, seasonId, activePlayerIds and observedAt are required");
    int closedMemberships = 0;
    for (PlayerTeamMembership membership :
        memberships.findAllByTeamIdAndSeasonId(teamId, seasonId)) {
      if (membership.isCurrent() && !activePlayerIds.contains(membership.getPlayer().getId())) {
        membership.close(observedAt);
        closedMemberships++;
      }
    }
    return closedMemberships;
  }
}
