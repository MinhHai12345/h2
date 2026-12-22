package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.DataQualityIssue;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.DataQualityStatus;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.SeasonAnalyticsDataQualityReport;
import com.h2football.module.analytics.domain.model.SeasonDataQualitySnapshot;
import com.h2football.module.analytics.domain.repository.SeasonDataQualitySnapshotRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class SeasonDataQualitySnapshotApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
  private SeasonAnalyticsDataQualityApplicationService dataQuality;
  private SeasonDataQualitySnapshotRepository repository;
  private SeasonDataQualitySnapshotApplicationService service;

  @BeforeEach
  void setUp() {
    dataQuality = mock(SeasonAnalyticsDataQualityApplicationService.class);
    repository = mock(SeasonDataQualitySnapshotRepository.class);
    service =
        new SeasonDataQualitySnapshotApplicationService(
            dataQuality, repository, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void capturesImmutableCoverageSnapshotForExecution() {
    when(dataQuality.assess(12L, Provider.SOFASCORE)).thenReturn(report());
    when(repository.findByExecutionId(99L)).thenReturn(Optional.empty());
    when(repository.save(any(SeasonDataQualitySnapshot.class)))
        .thenAnswer(
            invocation -> {
              SeasonDataQualitySnapshot snapshot = invocation.getArgument(0);
              ReflectionTestUtils.setField(snapshot, "id", 7L);
              return snapshot;
            });

    var result = service.capture(99L, 12L, Provider.SOFASCORE);

    assertThat(result.id()).isEqualTo(7L);
    assertThat(result.executionId()).isEqualTo(99L);
    assertThat(result.scoreCompletenessPercentage()).isEqualByComparingTo("90.00");
    assertThat(result.expectedGoalsCoveragePercentage()).isEqualByComparingTo("75.00");
    assertThat(result.analyticsCoveragePercentage()).isEqualByComparingTo("80.00");
    assertThat(result.totalIssueCount()).isEqualTo(3);
    verify(dataQuality).assess(12L, Provider.SOFASCORE);
  }

  @Test
  void captureIsIdempotentForSameExecution() {
    SeasonDataQualitySnapshot existing = snapshot(99L, NOW.minusSeconds(60));
    when(repository.findByExecutionId(99L)).thenReturn(Optional.of(existing));

    var result = service.capture(99L, 12L, Provider.SOFASCORE);

    assertThat(result.executionId()).isEqualTo(99L);
    verifyNoInteractions(dataQuality);
    verify(repository, never()).save(any());
  }

  @Test
  void returnsChronologicalHistoryAndCoverageChange() {
    SeasonDataQualitySnapshot first = snapshot(10L, NOW.minusSeconds(86400));
    SeasonDataQualitySnapshot latest = snapshot(11L, NOW.minusSeconds(3600));
    when(repository
            .findTop366BySeasonIdAndProviderAndCapturedAtGreaterThanEqualAndCapturedAtLessThanEqualOrderByCapturedAtDesc(
                12L, Provider.SOFASCORE, NOW.minusSeconds(90 * 86400L), NOW))
        .thenReturn(List.of(latest, first));

    var result = service.getHistory(12L, Provider.SOFASCORE, 90);

    assertThat(result.snapshots()).extracting("executionId").containsExactly(10L, 11L);
    assertThat(result.changeSinceFirstSnapshot().scoreCompletenessPercentagePoints())
        .isEqualByComparingTo("0.00");
    assertThat(result.changeSinceFirstSnapshot().expectedGoalsCoveragePercentagePoints())
        .isEqualByComparingTo("0.00");
  }

  @Test
  void validatesHistoryWindow() {
    assertThatThrownBy(() -> service.getHistory(12L, Provider.SOFASCORE, 366))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.getHistory(0L, Provider.SOFASCORE, 30))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private SeasonAnalyticsDataQualityReport report() {
    return new SeasonAnalyticsDataQualityReport(
        12L,
        Provider.SOFASCORE,
        DataQualityStatus.NEEDS_ATTENTION,
        20,
        10,
        1,
        new BigDecimal("90.00"),
        9,
        7,
        2,
        new BigDecimal("75.00"),
        16,
        12,
        2,
        4,
        new BigDecimal("80.00"),
        new BigDecimal("75.00"),
        List.of("Expected goals incomplete"),
        List.of(
            new DataQualityIssue(
                "EXPECTED_GOALS_INCOMPLETE", "HIGH", 1L, "Home", "Away", "Missing expected goals")),
        3,
        1,
        true,
        NOW);
  }

  private SeasonDataQualitySnapshot snapshot(Long executionId, Instant capturedAt) {
    return new SeasonDataQualitySnapshot(
        executionId,
        12L,
        Provider.SOFASCORE,
        capturedAt,
        "NEEDS_ATTENTION",
        20,
        10,
        1,
        new BigDecimal("90.00"),
        9,
        7,
        2,
        new BigDecimal("75.00"),
        16,
        12,
        2,
        4,
        new BigDecimal("80.00"),
        new BigDecimal("75.00"),
        3);
  }
}
