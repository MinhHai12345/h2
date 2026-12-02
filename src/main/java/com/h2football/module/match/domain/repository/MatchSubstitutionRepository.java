package com.h2football.module.match.domain.repository;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.MatchSubstitution;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

@RepositoryRestResource(collectionResourceRel = "matchSubstitutions", path = "match-substitutions")
public interface MatchSubstitutionRepository extends JpaRepository<MatchSubstitution, Long> {
  List<MatchSubstitution> findAllByMatchIdAndProviderOrderByMinuteAsc(Long matchId, Provider provider);
  @Override @RestResource(exported = false) <S extends MatchSubstitution> S save(S entity);
  @Override @RestResource(exported = false) void deleteById(Long id);
}
