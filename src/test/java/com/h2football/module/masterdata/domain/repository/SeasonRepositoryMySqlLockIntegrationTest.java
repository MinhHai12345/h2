package com.h2football.module.masterdata.domain.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.h2football.configuration.JpaAuditingConfiguration;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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
@Import(JpaAuditingConfiguration.class)
@Testcontainers(disabledWithoutDocker = true)
class SeasonRepositoryMySqlLockIntegrationTest {

  @Container
  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.4")
          .withDatabaseName("h2_football_test")
          .withUsername("h2_test")
          .withPassword("h2_test");

  @DynamicPropertySource
  static void configureDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", MYSQL::getJdbcUrl);
    registry.add("spring.datasource.username", MYSQL::getUsername);
    registry.add("spring.datasource.password", MYSQL::getPassword);
    registry.add("spring.datasource.driver-class-name", MYSQL::getDriverClassName);
  }

  @Autowired private SeasonRepository seasons;

  @Autowired private LeagueRepository leagues;

  @Autowired private PlatformTransactionManager transactionManager;

  private Long seasonId;

  @BeforeEach
  void createSeason() {
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);
    transaction.executeWithoutResult(
        status -> {
          League league = leagues.saveAndFlush(new League("LOCK_TEST", "Lock Test League"));
          Season season =
              seasons.saveAndFlush(
                  new Season(
                      league,
                      "2026",
                      "2026 Season",
                      LocalDate.of(2026, 1, 1),
                      LocalDate.of(2026, 12, 31)));
          seasonId = season.getId();
        });
  }

  @Test
  @Timeout(value = 20, unit = TimeUnit.SECONDS)
  @Transactional(propagation = Propagation.NOT_SUPPORTED)
  void serializesConcurrentSeasonIngestionTransactions() throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(2);
    CountDownLatch firstLockAcquired = new CountDownLatch(1);
    CountDownLatch releaseFirstTransaction = new CountDownLatch(1);
    CountDownLatch secondLockAcquired = new CountDownLatch(1);

    TransactionTemplate transaction = new TransactionTemplate(transactionManager);
    transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    try {
      Future<Long> first =
          executor.submit(
              () ->
                  transaction.execute(
                      status -> {
                        Long lockedId =
                            seasons.findLockedById(seasonId).orElseThrow().getId();
                        firstLockAcquired.countDown();
                        await(releaseFirstTransaction);
                        return lockedId;
                      }));

      assertThat(firstLockAcquired.await(5, TimeUnit.SECONDS)).isTrue();

      Future<Long> second =
          executor.submit(
              () ->
                  transaction.execute(
                      status -> {
                        Long lockedId =
                            seasons.findLockedById(seasonId).orElseThrow().getId();
                        secondLockAcquired.countDown();
                        return lockedId;
                      }));

      assertThat(secondLockAcquired.await(300, TimeUnit.MILLISECONDS)).isFalse();

      releaseFirstTransaction.countDown();

      assertThat(secondLockAcquired.await(5, TimeUnit.SECONDS)).isTrue();
      assertThat(first.get(5, TimeUnit.SECONDS)).isEqualTo(seasonId);
      assertThat(second.get(5, TimeUnit.SECONDS)).isEqualTo(seasonId);
    } finally {
      releaseFirstTransaction.countDown();
      executor.shutdownNow();
      executor.awaitTermination(5, TimeUnit.SECONDS);
    }
  }

  private static void await(CountDownLatch latch) {
    try {
      if (!latch.await(5, TimeUnit.SECONDS)) {
        throw new IllegalStateException("Timed out waiting to release the first transaction");
      }
    } catch (InterruptedException exception) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while holding the season lock", exception);
    }
  }
}
