package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.configuration.JpaAuditingConfiguration;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@DataJpaTest(
    properties = {
      "spring.profiles.active=test",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.flyway.enabled=false"
    })
@Import({
  JpaAuditingConfiguration.class,
  ExternalIdentityService.class,
  ExternalIdentityRegistrationService.class,
  ProviderEntityAliasService.class
})
class ExternalIdentityAtomicRegistrationIntegrationTest {

  @Autowired private ExternalIdentityRepository identities;

  @Autowired private ExternalIdentityService identityService;

  @Autowired private ExternalIdentityRegistrationService registrations;

  @Autowired private PlatformTransactionManager transactionManager;

  @Test
  void rollsBackProviderIdentityWithTheOwningTransaction() {
    long initialIdentityCount = identities.count();
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    transaction.executeWithoutResult(
        status -> {
          ExternalIdentity inserted =
              identityService.registerWithinCurrentTransaction(
                  ResourceType.MATCH, Provider.SOFASCORE, "match-atomic-rollback", 901L);

          assertThat(inserted.getId()).isNotNull();
          assertThat(
                  identities.findByResourceTypeAndProviderAndExternalId(
                      ResourceType.MATCH, Provider.SOFASCORE, "match-atomic-rollback"))
              .isPresent();

          status.setRollbackOnly();
        });

    assertThat(
            registrations.findBySource(
                ResourceType.MATCH, Provider.SOFASCORE, "match-atomic-rollback"))
        .isEmpty();
    assertThat(identities.count()).isEqualTo(initialIdentityCount);
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void rejectsRegistrationWhenNoOwningTransactionExists() {
    assertThatThrownBy(
            () ->
                identityService.registerWithinCurrentTransaction(
                    ResourceType.MATCH, Provider.SOFASCORE, "match-without-transaction", 902L))
        .isInstanceOf(IllegalTransactionStateException.class);
  }
}
