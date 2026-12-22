package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.configuration.JpaAuditingConfiguration;
import com.h2football.module.identity.application.ExternalIdentityRegistrationService;
import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.application.ProviderEntityAliasService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.repository.ExternalIdentityRepository;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.repository.LeagueRepository;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.masterdata.domain.repository.TeamRepository;
import com.h2football.module.match.application.MatchStatisticsApplicationService;
import com.h2football.module.match.domain.repository.MatchRepository;
import com.h2football.module.provider.MultiProviderSeasonDataClient.ProviderMatchRecord;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@DataJpaTest(
    properties = {
      "spring.jpa.hibernate.ddl-auto=create-drop",
      "spring.flyway.enabled=false"
    })
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
  JpaAuditingConfiguration.class,
  ExternalIdentityService.class,
  ExternalIdentityRegistrationService.class,
  ProviderEntityAliasService.class,
  ProviderSeasonPersistenceService.class
})
@Testcontainers(disabledWithoutDocker = true)
class ProviderSeasonPersistenceMySqlIntegrationTest {

  @Container
  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.4")
          .withDatabaseName("h2_ingestion_test")
          .withUsername("h2_test")
          .withPassword("h2_test");

  @DynamicPropertySource
  static void configureDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
    registry.add("spring.datasource.username", MYSQL::getUsername);
    registry.add("spring.datasource.password", MYSQL::getPassword);
    registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
  }

  @Autowired private ProviderSeasonPersistenceService persistence;
  @Autowired private LeagueRepository leagues;
  @Autowired private SeasonRepository seasons;
  @Autowired private TeamRepository teams;
  @Autowired private MatchRepository matches;
  @Autowired private ExternalIdentityRepository identities;
  @Autowired private PlatformTransactionManager transactionManager;

  @MockitoBean private MatchStatisticsApplicationService statistics;

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void commitsCanonicalMatchesAndProviderIdentitiesTogether() {
    long seasonId = createSeason();

    TransactionTemplate transaction = newTransaction();
    var result =
        transaction.execute(
            status ->
                persistence.persist(
                    Provider.FOOTBALL_DATA, seasonId, List.of(validFixture())));

    assertThat(result).isNotNull();
    assertThat(result.created()).isEqualTo(1);
    assertThat(matches.count()).isEqualTo(1);
    assertThat(teams.count()).isEqualTo(2);
    assertThat(identities.count()).isEqualTo(3);
  }

  @Test
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void rollsBackCanonicalMatchesTeamsAndProviderIdentitiesTogether() {
    long seasonId = createSeason();

    TransactionTemplate transaction = newTransaction();
    var result =
        transaction.execute(
            status -> {
              var syncResult =
                  persistence.persist(
                      Provider.FOOTBALL_DATA, seasonId, List.of(validFixture()));
              status.setRollbackOnly();
              return syncResult;
            });

    assertThat(result).isNotNull();
    assertThat(result.created()).isEqualTo(1);
    assertThat(matches.count()).isZero();
    assertThat(teams.count()).isZero();
    assertThat(identities.count()).isZero();
    assertThat(seasons.count()).isEqualTo(1);
    assertThat(leagues.count()).isEqualTo(1);
  }

  private long createSeason() {
    return newTransaction()
        .execute(
            status -> {
              String suffix = UUID.randomUUID().toString().substring(0, 8);
              League league =
                  leagues.saveAndFlush(new League("INGEST_" + suffix, "Ingestion Test"));
              Season season =
                  seasons.saveAndFlush(
                      new Season(
                          league,
                          "2026",
                          "2026 Test Season",
                          LocalDate.of(2026, 1, 1),
                          LocalDate.of(2026, 12, 31)));
              return season.getId();
            });
  }

  private TransactionTemplate newTransaction() {
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    return transaction;
  }

  private static ProviderMatchRecord validFixture() {
    return new ProviderMatchRecord(
        "fixture-atomic-1",
        "team-home-1",
        "Home Club",
        "team-away-2",
        "Away Club",
        Instant.parse("2026-08-16T19:00:00Z"),
        "FINISHED",
        2,
        1,
        "Round 1",
        null,
        null);
  }
}
