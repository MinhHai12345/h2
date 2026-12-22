package com.h2football.module.publication.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers(disabledWithoutDocker = true)
class ContentGenerationMigrationsMySqlTest {
  @Container
  private static final MySQLContainer<?> MYSQL =
      new MySQLContainer<>("mysql:8.4")
          .withDatabaseName("h2_migration_test")
          .withUsername("h2")
          .withPassword("h2");

  private static JdbcTemplate jdbc;

  @BeforeAll
  static void applyMigrations() throws SQLException {
    DataSource dataSource =
        new DriverManagerDataSource(MYSQL.getJdbcUrl(), MYSQL.getUsername(), MYSQL.getPassword());
    jdbc = new JdbcTemplate(dataSource);
    jdbc.execute(
        """
        CREATE TABLE content_drafts (
          id BIGINT NOT NULL AUTO_INCREMENT,
          PRIMARY KEY (id)
        )
        """);
    try (Connection connection = dataSource.getConnection()) {
      ScriptUtils.executeSqlScript(
          connection, new ClassPathResource("db/manual/V20261222_01__content_generation_runs.sql"));
      ScriptUtils.executeSqlScript(
          connection,
          new ClassPathResource("db/manual/V20261222_02__content_generation_intelligence.sql"));
      // Migration 02 is deliberately safe to repeat after a complete application.
      ScriptUtils.executeSqlScript(
          connection,
          new ClassPathResource("db/manual/V20261222_02__content_generation_intelligence.sql"));
      ScriptUtils.executeSqlScript(
          connection,
          new ClassPathResource(
              "db/manual/V20261222_03__single_active_editorial_strategy_profile.sql"));
    }
  }

  @Test
  void createsForeignKeyUniqueAlertIdentityAndRequiredIndexes() {
    assertThat(constraintCount("content_generation_runs", "fk_content_generation_runs_draft"))
        .isEqualTo(1);
    assertThat(constraintCount("content_generation_alerts", "uk_content_generation_alert_code"))
        .isEqualTo(1);
    assertThat(indexCount("content_generation_runs", "idx_content_generation_runs_draft"))
        .isEqualTo(1);
    assertThat(indexCount("content_generation_alerts", "idx_content_generation_alert_status"))
        .isEqualTo(1);
    assertThat(indexCount("content_generation_alerts", "idx_content_generation_alert_severity"))
        .isEqualTo(1);
    assertThat(indexCount("editorial_strategy_profiles", "idx_editorial_strategy_profile_status"))
        .isEqualTo(1);
    assertThat(
            indexCount(
                "editorial_strategy_profiles", "uk_editorial_strategy_profile_single_active"))
        .isEqualTo(1);
  }

  @Test
  void enforcesAtMostOneActiveEditorialStrategyProfile() {
    insertStrategyProfile("DRAFT");
    insertStrategyProfile("DRAFT");
    jdbc.update("UPDATE editorial_strategy_profiles SET status = 'ACTIVE' WHERE id = 1");
    assertThatThrownBy(
            () ->
                jdbc.update(
                    "UPDATE editorial_strategy_profiles SET status = 'ACTIVE' WHERE id = 2"))
        .isInstanceOf(DataAccessException.class);
  }

  @Test
  void concurrentAlertDetectionsRemainUniqueAndResolvedAlertsReopen() throws Exception {
    insertAlert("CONCURRENT_ALERT");
    java.util.concurrent.CountDownLatch start = new java.util.concurrent.CountDownLatch(1);
    java.util.concurrent.ExecutorService executor =
        java.util.concurrent.Executors.newFixedThreadPool(2);
    try {
      var first =
          executor.submit(
              () -> {
                start.await();
                recordAlertDetection("CONCURRENT_ALERT");
                return null;
              });
      var second =
          executor.submit(
              () -> {
                start.await();
                recordAlertDetection("CONCURRENT_ALERT");
                return null;
              });
      start.countDown();
      first.get();
      second.get();
    } finally {
      executor.shutdownNow();
    }

    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM content_generation_alerts WHERE alert_code = 'CONCURRENT_ALERT'",
                Integer.class))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT occurrence_count FROM content_generation_alerts WHERE alert_code = 'CONCURRENT_ALERT'",
                Long.class))
        .isEqualTo(3L);

    jdbc.update(
        """
        UPDATE content_generation_alerts
        SET status = 'RESOLVED', acknowledged_by = 'operator',
            acknowledged_at = CURRENT_TIMESTAMP(6), resolved_by = 'operator',
            resolved_at = CURRENT_TIMESTAMP(6)
        WHERE alert_code = 'CONCURRENT_ALERT'
        """);
    recordAlertDetection("CONCURRENT_ALERT");

    assertThat(
            jdbc.queryForObject(
                "SELECT status FROM content_generation_alerts WHERE alert_code = 'CONCURRENT_ALERT'",
                String.class))
        .isEqualTo("OPEN");
    assertThat(
            jdbc.queryForObject(
                "SELECT occurrence_count FROM content_generation_alerts WHERE alert_code = 'CONCURRENT_ALERT'",
                Long.class))
        .isEqualTo(1L);
    assertThat(
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM content_generation_alerts WHERE alert_code = 'CONCURRENT_ALERT' AND acknowledged_at IS NULL AND resolved_at IS NULL",
                Integer.class))
        .isEqualTo(1);
  }

  @Test
  void enforcesDraftForeignKeyAndUniqueAlertIdentity() {
    assertThatThrownBy(
            () ->
                jdbc.update(
                    """
        INSERT INTO content_generation_runs
          (draft_id, status, latency_millis, created_at, updated_at)
        VALUES (999, 'SKIPPED', 0, CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
        """))
        .isInstanceOf(DataAccessException.class);

    insertAlert("LOW_SUCCESS_RATE");
    assertThatThrownBy(() -> insertAlert("LOW_SUCCESS_RATE"))
        .isInstanceOf(DataAccessException.class);
  }

  private int constraintCount(String table, String constraint) {
    Integer count =
        jdbc.queryForObject(
            """
        SELECT COUNT(*)
        FROM information_schema.table_constraints
        WHERE table_schema = DATABASE()
          AND table_name = ?
          AND constraint_name = ?
        """,
            Integer.class,
            table,
            constraint);
    return count == null ? 0 : count;
  }

  private int indexCount(String table, String index) {
    Integer count =
        jdbc.queryForObject(
            """
        SELECT COUNT(*)
        FROM information_schema.statistics
        WHERE table_schema = DATABASE()
          AND table_name = ?
          AND index_name = ?
        """,
            Integer.class,
            table,
            index);
    return count == null ? 0 : count;
  }

  private void insertStrategyProfile(String status) {
    jdbc.update(
        """
        INSERT INTO editorial_strategy_profiles
          (report_from, report_to, minimum_sample_size, status, payload_json,
           created_at, updated_at)
        VALUES (CURRENT_TIMESTAMP(6), DATE_ADD(CURRENT_TIMESTAMP(6), INTERVAL 1 DAY),
                5, ?, '{}', CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
        """,
        status);
  }

  private void recordAlertDetection(String alertCode) {
    jdbc.update(
        """
        INSERT INTO content_generation_alerts (
            alert_code, severity, message, recommendation, status,
            first_detected_at, last_detected_at, occurrence_count, version,
            created_at, updated_at
        ) VALUES (
            ?, 'WARNING', 'updated message', 'updated recommendation', 'OPEN',
            CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6), 1, 0,
            CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6)
        )
        ON DUPLICATE KEY UPDATE
            first_detected_at = IF(status = 'RESOLVED', VALUES(last_detected_at), first_detected_at),
            occurrence_count = IF(status = 'RESOLVED', 1, occurrence_count + 1),
            acknowledged_by = IF(status = 'RESOLVED', NULL, acknowledged_by),
            acknowledged_at = IF(status = 'RESOLVED', NULL, acknowledged_at),
            resolved_by = IF(status = 'RESOLVED', NULL, resolved_by),
            resolved_at = IF(status = 'RESOLVED', NULL, resolved_at),
            severity = VALUES(severity),
            message = VALUES(message),
            recommendation = VALUES(recommendation),
            last_detected_at = VALUES(last_detected_at),
            status = IF(status = 'RESOLVED', 'OPEN', status),
            version = version + 1,
            updated_at = VALUES(updated_at)
        """,
        alertCode);
  }

  private void insertAlert(String alertCode) {
    jdbc.update(
        """
        INSERT INTO content_generation_alerts
          (alert_code, severity, message, recommendation, status,
           first_detected_at, last_detected_at, occurrence_count, version,
           created_at, updated_at)
        VALUES (?, 'WARNING', 'message', 'recommendation', 'OPEN',
                CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6), 1, 0,
                CURRENT_TIMESTAMP(6), CURRENT_TIMESTAMP(6))
        """,
        alertCode);
  }
}
