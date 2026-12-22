package com.h2football.module.identity.application;

import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Inserts an external identity in an isolated transaction so a unique-key race does not mark the
 * caller's transaction as rollback-only.
 */
@Service
public class ExternalIdentityRegistrationService {
  private final ExternalIdentityRepository identities;

  public ExternalIdentityRegistrationService(ExternalIdentityRepository identities) {
    this.identities = identities;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public ExternalIdentity insert(ExternalIdentity identity) {
    return identities.saveAndFlush(identity);
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
  public Optional<ExternalIdentity> findBySource(
      ResourceType resourceType, Provider provider, String externalId) {
    return identities.findByResourceTypeAndProviderAndExternalId(
        resourceType, provider, externalId);
  }
}
