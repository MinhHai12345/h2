package com.h2football.module.identity.domain.repository;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.ProviderEntityAlias;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProviderEntityAliasRepository extends JpaRepository<ProviderEntityAlias, Long> {
  Optional<ProviderEntityAlias> findByExternalIdentityIdAndAliasTypeAndNormalizedValue(
      Long externalIdentityId, AliasType aliasType, String normalizedValue);

  List<ProviderEntityAlias> findAllByExternalIdentityId(Long externalIdentityId);
}
