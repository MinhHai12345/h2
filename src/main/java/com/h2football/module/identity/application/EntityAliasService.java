package com.h2football.module.identity.application;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.EntityAlias;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.EntityAliasRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EntityAliasService {
  private final EntityAliasRepository aliases;

  public EntityAliasService(EntityAliasRepository aliases) {
    this.aliases = aliases;
  }

  public EntityAlias register(
      ResourceType resourceType,
      Long canonicalId,
      AliasType aliasType,
      String alias,
      String language,
      boolean preferred) {
    String normalized = AliasNormalizer.normalize(alias);
    if (normalized == null) throw new IllegalArgumentException("alias must not be blank");
    if (alias.trim().length() > 180 || normalized.length() > 180)
      throw new IllegalArgumentException("alias exceeds 180 characters");
    Optional<EntityAlias> existing =
        aliases.findByResourceTypeAndCanonicalIdAndAliasTypeAndNormalizedAlias(
            resourceType, canonicalId, aliasType, normalized);
    if (existing.isPresent()) return existing.get();
    return aliases.save(
        new EntityAlias(
            resourceType, canonicalId, aliasType, alias, normalized, language, preferred));
  }

  @Transactional(readOnly = true)
  public Optional<Long> resolve(ResourceType resourceType, AliasType aliasType, String alias) {
    String normalized = AliasNormalizer.normalize(alias);
    if (normalized == null) return Optional.empty();
    List<EntityAlias> matches =
        aliases.findAllByResourceTypeAndAliasTypeAndNormalizedAlias(
            resourceType, aliasType, normalized);
    List<Long> canonicalIds = matches.stream().map(EntityAlias::getCanonicalId).distinct().toList();
    if (canonicalIds.size() > 1)
      throw new IllegalStateException(
          "Ambiguous canonical alias for " + resourceType + ": " + alias);
    return canonicalIds.stream().findFirst();
  }
}
