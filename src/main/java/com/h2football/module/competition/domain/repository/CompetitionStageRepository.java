package com.h2football.module.competition.domain.repository;

import com.h2football.module.competition.domain.model.CompetitionStage;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

@RepositoryRestResource(collectionResourceRel = "competitionStages", path = "competition-stages")
public interface CompetitionStageRepository extends JpaRepository<CompetitionStage, Long> {
  List<CompetitionStage> findAllBySeasonIdOrderByDisplayOrderAsc(Long seasonId);
  @Override @RestResource(exported = false) <S extends CompetitionStage> S save(S entity);
  @Override @RestResource(exported = false) void deleteById(Long id);
}
