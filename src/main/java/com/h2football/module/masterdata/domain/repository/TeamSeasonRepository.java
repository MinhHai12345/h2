package com.h2football.module.masterdata.domain.repository;

import com.h2football.module.masterdata.domain.model.TeamSeason;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamSeasonRepository extends JpaRepository<TeamSeason, Long> {
  Optional<TeamSeason> findByTeamIdAndSeasonId(Long teamId, Long seasonId);

  List<TeamSeason> findAllBySeasonId(Long seasonId);
}
