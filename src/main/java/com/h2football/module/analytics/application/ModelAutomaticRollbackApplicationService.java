package com.h2football.module.analytics.application;

import com.h2football.module.identity.domain.model.Provider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelAutomaticRollbackApplicationService {
  private final ModelRegistryApplicationService registry;

  public ModelAutomaticRollbackApplicationService(ModelRegistryApplicationService registry) {
    this.registry = registry;
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public ModelRegistryApplicationService.ModelRollbackResult rollback(
      Provider provider, String previousVersion, String expectedCurrentVersion,
      String actor, String reason) {
    return registry.rollback(provider, previousVersion, expectedCurrentVersion, actor, reason);
  }
}
