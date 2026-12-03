package com.h2football.module.masterdata.application;

import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.masterdata.domain.model.TeamSeason;
import com.h2football.module.masterdata.domain.repository.TeamSeasonRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TeamSeasonApplicationService {
  private final TeamSeasonRepository teamSeasons;

  public TeamSeasonApplicationService(TeamSeasonRepository teamSeasons) {
    this.teamSeasons = teamSeasons;
  }

  public TeamSeason upsert(Team team, Season season) {
    if (team == null || team.getId() == null || season == null || season.getId() == null)
      throw new IllegalArgumentException("Persisted team and season are required");

    return teamSeasons
        .findByTeamIdAndSeasonId(team.getId(), season.getId())
        .orElseGet(() -> teamSeasons.save(new TeamSeason(team, season, season.getStartDate())));
  }
}
