package com.h2football.module.match.domain.repository;

import com.h2football.module.match.domain.model.MatchOfficial;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;
import org.springframework.data.rest.core.annotation.RestResource;

@RepositoryRestResource(collectionResourceRel = "matchOfficials", path = "match-officials")
public interface MatchOfficialRepository extends JpaRepository<MatchOfficial, Long> {
  List<MatchOfficial> findAllByMatchIdOrderByDisplayOrderAsc(Long matchId);
  @Override @RestResource(exported = false) <S extends MatchOfficial> S save(S entity);
  @Override @RestResource(exported = false) void deleteById(Long id);
}
