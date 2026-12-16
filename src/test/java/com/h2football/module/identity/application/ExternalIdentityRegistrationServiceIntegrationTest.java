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
import org.springframework.dao.DataIntegrityViolationException;

@DataJpaTest(
    properties = {
      "spring.profiles.active=test",
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.flyway.enabled=false"
    })
@Import({JpaAuditingConfiguration.class, ExternalIdentityRegistrationService.class})
class ExternalIdentityRegistrationServiceIntegrationTest {

  @Autowired private ExternalIdentityRepository identities;

  @Autowired private ExternalIdentityRegistrationService registrations;

  @Test
  void commitsIdentityInAnIndependentTransaction() {
    ExternalIdentity inserted =
        registrations.insert(
            new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-commit", 700L));

    assertThat(inserted.getId()).isNotNull();
    assertThat(
            registrations.findBySource(
                ResourceType.MATCH, Provider.SOFASCORE, "match-commit"))
        .get()
        .extracting(ExternalIdentity::getCanonicalId)
        .isEqualTo(700L);
  }

  @Test
  void keepsRegistrationServiceUsableAfterUniqueConstraintViolation() {
    registrations.insert(
        new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-conflict", 700L));

    assertThatThrownBy(
            () ->
                registrations.insert(
                    new ExternalIdentity(
                        ResourceType.MATCH, Provider.SOFASCORE, "match-conflict", 701L)))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(
            registrations.findBySource(
                ResourceType.MATCH, Provider.SOFASCORE, "match-conflict"))
        .get()
        .extracting(ExternalIdentity::getCanonicalId)
        .isEqualTo(700L);
    assertThat(identities.count()).isEqualTo(1L);
  }
}
