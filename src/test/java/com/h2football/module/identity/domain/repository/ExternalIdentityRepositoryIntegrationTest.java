package com.h2football.module.identity.domain.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.h2football.configuration.JpaAuditingConfiguration;
import com.h2football.module.identity.domain.model.ExternalIdentity;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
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
@Import(JpaAuditingConfiguration.class)
class ExternalIdentityRepositoryIntegrationTest {

  @Autowired private ExternalIdentityRepository identities;

  @Test
  void enforcesUniqueProviderIdentityAcrossConcurrentRegistrationAttempts() {
    identities.saveAndFlush(
        new ExternalIdentity(ResourceType.MATCH, Provider.SOFASCORE, "match-123", 700L));

    assertThatThrownBy(
            () ->
                identities.saveAndFlush(
                    new ExternalIdentity(
                        ResourceType.MATCH, Provider.SOFASCORE, "match-123", 701L)))
        .isInstanceOf(DataIntegrityViolationException.class);

    assertThat(
            identities.findByResourceTypeAndProviderAndExternalId(
                ResourceType.MATCH, Provider.SOFASCORE, "match-123"))
        .get()
        .extracting(ExternalIdentity::getCanonicalId)
        .isEqualTo(700L);
  }

  @Test
  void allowsDifferentProvidersToRegisterTheSameExternalIdentifier() {
    identities.saveAndFlush(
        new ExternalIdentity(ResourceType.TEAM, Provider.SOFASCORE, "team-42", 200L));

    ExternalIdentity saved =
        identities.saveAndFlush(
            new ExternalIdentity(ResourceType.TEAM, Provider.FOOTBALL_DATA, "team-42", 200L));

    assertThat(saved.getId()).isNotNull();
    assertThat(
            identities.findAllByResourceTypeAndProviderAndCanonicalId(
                ResourceType.TEAM, Provider.FOOTBALL_DATA, 200L))
        .hasSize(1);
  }
}
