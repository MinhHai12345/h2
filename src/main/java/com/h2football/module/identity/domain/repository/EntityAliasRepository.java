package com.h2football.module.identity.domain.repository;

import com.h2football.module.identity.domain.model.EntityAlias;
import com.h2football.module.identity.domain.model.ResourceType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EntityAliasRepository extends JpaRepository<EntityAlias, Long> {
  Optional<EntityAlias> findByResourceTypeAndCanonicalIdAndAliasTypeAndNormalizedAlias(
      ResourceType resourceType,
      Long canonicalId,
      com.h2football.module.identity.domain.model.AliasType aliasType,
      String normalizedAlias);

  List<EntityAlias> findAllByResourceTypeAndAliasTypeAndNormalizedAlias(
      ResourceType resourceType,
      com.h2football.module.identity.domain.model.AliasType aliasType,
      String normalizedAlias);
}
