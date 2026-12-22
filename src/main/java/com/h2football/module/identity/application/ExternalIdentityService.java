package com.h2football.module.identity.application;

import com.h2football.module.identity.domain.model.AliasType;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ExternalIdentityService {
  private final ExternalIdentityRepository identities;
  private final ProviderEntityAliasService providerAliases;
  private final ExternalIdentityRegistrationService registrations;

  public ExternalIdentityService(ExternalIdentityRepository identities) {
    this(identities, null, null);
  }

  @Autowired
  public ExternalIdentityService(
      ExternalIdentityRepository identities,
      ProviderEntityAliasService providerAliases,
      ExternalIdentityRegistrationService registrations) {
    this.identities = identities;
    this.providerAliases = providerAliases;
    this.registrations = registrations;
  }

  @Transactional(readOnly = true)
  public List<ExternalIdentity> findAllActiveIdentities(
      ResourceType resourceType, Provider provider) {
    if (resourceType == null || provider == null) {
      throw new IllegalArgumentException("resourceType and provider must not be null");
    }
    return identities.findAllByResourceTypeAndProviderAndActiveTrue(resourceType, provider);
  }

  @Transactional(readOnly = true)
  public Optional<Long> findCanonicalId(
      ResourceType resourceType, Provider provider, String externalId) {
    return identities
        .findByResourceTypeAndProviderAndExternalId(resourceType, provider, normalize(externalId))
        .map(ExternalIdentity::getCanonicalId);
  }

  @Transactional(readOnly = true)
  public Optional<String> findExternalId(
      ResourceType resourceType, Provider provider, Long canonicalId) {
    return findIdentity(resourceType, provider, canonicalId).map(ExternalIdentity::getExternalId);
  }

  @Transactional(readOnly = true)
  public Optional<ExternalIdentity> findIdentityByExternalId(
      ResourceType resourceType, Provider provider, String externalId) {
    if (resourceType == null || provider == null) {
      throw new IllegalArgumentException("resourceType and provider must not be null");
    }
    return identities.findByResourceTypeAndProviderAndExternalId(
        resourceType, provider, normalize(externalId));
  }

  @Transactional(readOnly = true)
  public Optional<ExternalIdentity> findIdentity(
      ResourceType resourceType, Provider provider, Long canonicalId) {
    validateCanonicalLookup(resourceType, provider, canonicalId);
    List<ExternalIdentity> matches =
        identities.findAllByResourceTypeAndProviderAndCanonicalId(
            resourceType, provider, canonicalId);
    if (matches.size() > 1) {
      throw new IllegalStateException(
          "Multiple external identities found for "
              + resourceType
              + " "
              + provider
              + " canonical ID "
              + canonicalId);
    }
    return matches.stream().findFirst();
  }

  public ExternalIdentity register(
      ResourceType resourceType, Provider provider, String externalId, Long canonicalId) {
    if (resourceType == null || provider == null) {
      throw new IllegalArgumentException("resourceType and provider must not be null");
    }
    if (canonicalId == null || canonicalId <= 0) {
      throw new IllegalArgumentException("canonicalId must be positive");
    }

    String normalizedExternalId = normalize(externalId);
    Optional<ExternalIdentity> existing =
        identities.findByResourceTypeAndProviderAndExternalId(
            resourceType, provider, normalizedExternalId);
    if (existing.isPresent()) {
      ExternalIdentity identity = existing.get();
      if (!identity.getCanonicalId().equals(canonicalId)) {
        throw new ExternalIdentityConflictException(
            resourceType, provider, normalizedExternalId, identity.getCanonicalId(), canonicalId);
      }
      return identity;
    }

    ExternalIdentity candidate =
        new ExternalIdentity(resourceType, provider, normalizedExternalId, canonicalId);
    if (registrations == null) {
      return identities.save(candidate);
    }

    try {
      return registrations.insert(candidate);
    } catch (DataIntegrityViolationException exception) {
      ExternalIdentity concurrentIdentity =
          registrations
              .findBySource(resourceType, provider, normalizedExternalId)
              .orElseThrow(() -> exception);
      if (!concurrentIdentity.getCanonicalId().equals(canonicalId)) {
        throw new ExternalIdentityConflictException(
            resourceType,
            provider,
            normalizedExternalId,
            concurrentIdentity.getCanonicalId(),
            canonicalId);
      }
      return concurrentIdentity;
    }
  }

  /**
   * Registers an identity in the caller's transaction.
   *
   * <p>Use this when the canonical entity and its provider mapping must commit or roll back
   * together. The season lock in the match ingestion flow serializes registrations for a season.
   */
  @Transactional(propagation = Propagation.MANDATORY)
  public ExternalIdentity registerWithinCurrentTransaction(
      ResourceType resourceType, Provider provider, String externalId, Long canonicalId) {
    if (resourceType == null || provider == null) {
      throw new IllegalArgumentException("resourceType and provider must not be null");
    }
    if (canonicalId == null || canonicalId <= 0) {
      throw new IllegalArgumentException("canonicalId must be positive");
    }

    String normalizedExternalId = normalize(externalId);
    Optional<ExternalIdentity> existing =
        identities.findByResourceTypeAndProviderAndExternalId(
            resourceType, provider, normalizedExternalId);
    if (existing.isPresent()) {
      ExternalIdentity identity = existing.get();
      if (!identity.getCanonicalId().equals(canonicalId)) {
        throw new ExternalIdentityConflictException(
            resourceType, provider, normalizedExternalId, identity.getCanonicalId(), canonicalId);
      }
      return identity;
    }

    return identities.saveAndFlush(
        new ExternalIdentity(resourceType, provider, normalizedExternalId, canonicalId));
  }

  public ExternalIdentity updateProviderSlugs(
      ResourceType resourceType,
      Provider provider,
      String externalId,
      String slug,
      String categorySlug) {
    if (resourceType == null || provider == null) {
      throw new IllegalArgumentException("resourceType and provider must not be null");
    }
    ExternalIdentity identity =
        identities
            .findByResourceTypeAndProviderAndExternalId(
                resourceType, provider, normalize(externalId))
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "External identity not found for "
                            + resourceType
                            + " "
                            + provider
                            + " external ID "
                            + externalId));
    identity.updateSlugs(slug, categorySlug);
    if (providerAliases != null && identity.getId() != null) {
      if (slug != null && !slug.isBlank())
        providerAliases.register(identity, AliasType.SLUG, slug, null, true);
      if (categorySlug != null && !categorySlug.isBlank())
        providerAliases.register(identity, AliasType.CATEGORY_SLUG, categorySlug, null, true);
    }
    return identity;
  }

  private static void validateCanonicalLookup(
      ResourceType resourceType, Provider provider, Long canonicalId) {
    if (resourceType == null || provider == null || canonicalId == null || canonicalId <= 0) {
      throw new IllegalArgumentException(
          "resourceType, provider and positive canonicalId are required");
    }
  }

  private String normalize(String externalId) {
    if (externalId == null || externalId.isBlank()) {
      throw new IllegalArgumentException("externalId must not be blank");
    }
    return externalId.trim();
  }
}
