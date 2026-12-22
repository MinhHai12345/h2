package com.h2football.module.player.domain.repository;

import com.h2football.module.player.domain.model.PlayerTeamMembership;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PlayerTeamMembershipRepository extends JpaRepository<PlayerTeamMembership, Long> {
  List<PlayerTeamMembership> findAllByPlayerIdOrderByStartDateDesc(Long playerId);

  List<PlayerTeamMembership> findAllByTeamIdOrderByStartDateDesc(Long teamId);

  Optional<PlayerTeamMembership> findFirstByPlayerIdAndTeamIdAndSeasonIdAndCurrentTrue(
      Long playerId, Long teamId, Long seasonId);

  List<PlayerTeamMembership> findAllByPlayerIdAndTeamIdAndSeasonIdOrderByStartDateDesc(
      Long playerId, Long teamId, Long seasonId);

  List<PlayerTeamMembership> findAllByTeamIdAndSeasonId(Long teamId, Long seasonId);
}
