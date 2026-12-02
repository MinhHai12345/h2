package com.h2football.module.masterdata.application;

import com.h2football.module.masterdata.domain.model.Coach;
import com.h2football.module.masterdata.domain.model.CoachTeamMembership;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.masterdata.domain.repository.CoachRepository;
import com.h2football.module.masterdata.domain.repository.CoachTeamMembershipRepository;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.masterdata.domain.repository.TeamSeasonRepository;
import com.h2football.module.player.domain.model.Player;
import com.h2football.module.player.domain.model.PlayerTeamMembership;
import com.h2football.module.player.domain.repository.PlayerRepository;
import com.h2football.module.player.domain.repository.PlayerTeamMembershipRepository;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class CanonicalRelationshipApplicationService {
  private final TeamRepository teams;
  private final SeasonRepository seasons;
  private final PlayerRepository players;
  private final CoachRepository coaches;
  private final TeamSeasonRepository teamSeasons;
  private final PlayerTeamMembershipRepository playerMemberships;
  private final CoachTeamMembershipRepository coachMemberships;

  public CanonicalRelationshipApplicationService(
      TeamRepository teams,
      SeasonRepository seasons,
      PlayerRepository players,
      CoachRepository coaches,
      TeamSeasonRepository teamSeasons,
      PlayerTeamMembershipRepository playerMemberships,
      CoachTeamMembershipRepository coachMemberships) {
    this.teams = teams;
    this.seasons = seasons;
    this.players = players;
    this.coaches = coaches;
    this.teamSeasons = teamSeasons;
    this.playerMemberships = playerMemberships;
    this.coachMemberships = coachMemberships;
  }

  public TeamSeason registerTeamSeason(Long teamId, Long seasonId, LocalDate joinedAt) {
    Team team = teams.findById(teamId)
        .orElseThrow(() -> new MasterDataNotFoundException("Team", teamId));
    Season season = seasons.findById(seasonId)
        .orElseThrow(() -> new MasterDataNotFoundException("Season", seasonId));
    if (teamSeasons.findByTeamIdAndSeasonId(teamId, seasonId).isPresent())
      throw new DuplicateMasterDataException(
          "Team " + teamId + " is already registered in season " + seasonId);
    return teamSeasons.save(new TeamSeason(team, season, joinedAt));
  }

  public PlayerTeamMembership registerPlayerMembership(
      Long playerId,
      Long teamId,
      Long seasonId,
      Integer shirtNumber,
      String position,
      String membershipType,
      LocalDate startDate,
      LocalDate endDate) {
    Player player = players.findById(playerId)
        .orElseThrow(() -> new MasterDataNotFoundException("Player", playerId));
    Team team = teams.findById(teamId)
        .orElseThrow(() -> new MasterDataNotFoundException("Team", teamId));
    Season season = seasonId == null ? null : seasons.findById(seasonId)
        .orElseThrow(() -> new MasterDataNotFoundException("Season", seasonId));
    PlayerTeamMembership membership =
        new PlayerTeamMembership(
            player, team, season, shirtNumber, position, membershipType, startDate, endDate);
    return playerMemberships.save(membership);
  }

  public CoachTeamMembership registerCoachMembership(
      Long coachId, Long teamId, String role, LocalDate startDate, LocalDate endDate) {
    Coach coach = coaches.findById(coachId)
        .orElseThrow(() -> new MasterDataNotFoundException("Coach", coachId));
    Team team = teams.findById(teamId)
        .orElseThrow(() -> new MasterDataNotFoundException("Team", teamId));
    return coachMemberships.save(
        new CoachTeamMembership(coach, team, role, startDate, endDate));
  }
}
