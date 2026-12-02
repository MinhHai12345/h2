package com.h2football.module.competition.domain.repository;

import com.h2football.module.competition.domain.model.CompetitionGroup;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

@RepositoryRestResource(collectionResourceRel = "competitionGroups", path = "competition-groups")
public interface CompetitionGroupRepository extends JpaRepository<CompetitionGroup, Long> {
  List<CompetitionGroup> findAllByStageIdOrderByDisplayOrderAsc(Long stageId);
  @Override @RestResource(exported = false) <S extends CompetitionGroup> S save(S entity);
  @Override @RestResource(exported = false) void deleteById(Long id);
}
