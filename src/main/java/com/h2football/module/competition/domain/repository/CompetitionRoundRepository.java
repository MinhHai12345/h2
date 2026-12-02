package com.h2football.module.competition.domain.repository;

import com.h2football.module.competition.domain.model.CompetitionRound;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

@RepositoryRestResource(collectionResourceRel = "competitionRounds", path = "competition-rounds")
public interface CompetitionRoundRepository extends JpaRepository<CompetitionRound, Long> {
  List<CompetitionRound> findAllByStageIdOrderByRoundNumberAsc(Long stageId);
  @Override @RestResource(exported = false) <S extends CompetitionRound> S save(S entity);
  @Override @RestResource(exported = false) void deleteById(Long id);
}
