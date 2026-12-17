package com.h2football.module.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.configuration.JpaAuditingConfiguration;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest(
    properties = {
      "spring.profiles.active=test",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.flyway.enabled=false"
    })
@Import({
  JpaAuditingConfiguration.class,
  ExternalIdentityRegistrationService.class,
  ExternalIdentityService.class,
  ProviderEntityAliasService.class
})
class ExternalIdentityRegistrationServiceIntegrationTest {

  @Autowired private ExternalIdentityRepository identities;

  @Autowired private ExternalIdentityRegistrationService registrations;

  @Autowired private ExternalIdentityService identityService;

  @Test
  void commitsIdentityInAnIndependentTransaction() {
    ExternalIdentity inserted =
        registrations.insert(
            new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-commit", 700L));

    assertThat(inserted.getId()).isNotNull();
    assertThat(
            registrations.findBySource(ResourceType.MATCH, Provider.SOFASCORE, "match-commit"))
        .get()
        .extracting(ExternalIdentity::getCanonicalId)
        .isEqualTo(700L);
  }

  @Test
  void keepsRegistrationServiceUsableAfterUniqueConstraintViolation() {
    long existingIdentityCount = identities.count();
    registrations.insert(
        new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-conflict", 700L));

    assertThatThrownBy(
            () ->
                registrations.insert(
                    new ExternalIdentity(
                        ResourceType.MATCH, Provider.SOFASCORE, "match-conflict", 701L)))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(
            registrations.findBySource(ResourceType.MATCH, Provider.SOFASCORE, "match-conflict"))
        .get()
        .extracting(ExternalIdentity::getCanonicalId)
        .isEqualTo(700L);
    assertThat(identities.count()).isEqualTo(existingIdentityCount + 1L);
  }

  @Test
  void concurrentRegistrationsReuseTheSameCanonicalMapping() throws Exception {
    long existingIdentityCount = identities.count();
    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch ready = new CountDownLatch(2);
    CountDownLatch start = new CountDownLatch(1);
    try {
      Future<ExternalIdentity> first =
          executor.submit(
              () -> registerConcurrently(ready, start, ResourceType.MATCH, "match-race", 900L));
      Future<ExternalIdentity> second =
          executor.submit(
              () -> registerConcurrently(ready, start, ResourceType.MATCH, "match-race", 900L));

      assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
      start.countDown();

      ExternalIdentity firstResult = first.get(10, TimeUnit.SECONDS);
      ExternalIdentity secondResult = second.get(10, TimeUnit.SECONDS);

      assertThat(firstResult.getId()).isNotNull();
      assertThat(secondResult.getId()).isEqualTo(firstResult.getId());
      assertThat(identities.count()).isEqualTo(existingIdentityCount + 1L);
    } finally {
      start.countDown();
      executor.shutdownNow();
      assertThat(executor.awaitTermination(5, TimeUnit.SECONDS)).isTrue();
    }
  }

  private ExternalIdentity registerConcurrently(
      CountDownLatch ready,
      CountDownLatch start,
      ResourceType resourceType,
      String externalId,
      Long canonicalId)
      throws InterruptedException {
    ready.countDown();
    if (!start.await(5, TimeUnit.SECONDS)) {
      throw new IllegalStateException("Concurrent registration did not start");
    }
    return identityService.register(
        resourceType, Provider.SOFASCORE, externalId, canonicalId);
  }
}
