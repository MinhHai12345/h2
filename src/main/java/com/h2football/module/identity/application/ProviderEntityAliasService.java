package com.h2football.module.identity.application;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.ProviderEntityAlias;
import com.h2football.module.identity.domain.repository.ProviderEntityAliasRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ProviderEntityAliasService {
  private final ProviderEntityAliasRepository aliases;

  public ProviderEntityAliasService(ProviderEntityAliasRepository aliases) {
    this.aliases = aliases;
  }

  public ProviderEntityAlias register(
      ExternalIdentity identity,
      AliasType aliasType,
      String aliasValue,
      String language,
      boolean primary) {
    if (identity == null || identity.getId() == null)
      throw new IllegalArgumentException("A persisted external identity is required");
    String normalized = AliasNormalizer.normalize(aliasValue);
    if (normalized == null) throw new IllegalArgumentException("aliasValue must not be blank");
    if (aliasValue.trim().length() > 500 || normalized.length() > 500)
      throw new IllegalArgumentException("aliasValue exceeds 500 characters");
    Optional<ProviderEntityAlias> existing =
        aliases.findByExternalIdentityIdAndAliasTypeAndNormalizedValue(
            identity.getId(), aliasType, normalized);
    if (existing.isPresent()) return existing.get();
    return aliases.save(
        new ProviderEntityAlias(identity, aliasType, aliasValue, normalized, language, primary));
  }

  @Transactional(readOnly = true)
  public List<ProviderEntityAlias> findByIdentity(Long externalIdentityId) {
    return aliases.findAllByExternalIdentityId(externalIdentityId);
  }
}
