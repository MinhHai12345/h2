package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import com.h2football.module.analytics.domain.model.SeasonDataQualityExecutionStatus;
import com.h2football.module.analytics.domain.repository.SeasonDataQualityExecutionRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class SeasonDataQualityTrendApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
  private SeasonDataQualityExecutionRepository executions;
  private SeasonDataQualityTrendApplicationService service;

  @BeforeEach
  void setUp() {
    executions = Mockito.mock(SeasonDataQualityExecutionRepository.class);
    service =
        new SeasonDataQualityTrendApplicationService(executions, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void aggregatesDailyExecutionAndRemediationRatesExcludingPreviewRuns() {
    when(executions
            .findTop501BySeasonIdAndStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAtDesc(
                12L, NOW.minusSeconds(2 * 86400L), NOW))
        .thenReturn(
            List.of(
                execution(
                    NOW.minusSeconds(1800L),
                    false,
                    SeasonDataQualityExecutionStatus.PARTIAL_FAILURE,
                    5,
                    2,
                    1,
                    4,
                    2,
                    1,
                    90),
                execution(
                    NOW.minusSeconds(86400L + 1800L),
                    true,
                    SeasonDataQualityExecutionStatus.COMPLETED,
                    10,
                    2,
                    0,
                    5,
                    1,
                    2,
                    30),
                execution(
                    NOW.minusSeconds(86400L + 3600L),
                    false,
                    SeasonDataQualityExecutionStatus.COMPLETED,
                    10,
                    8,
                    2,
                    5,
                    4,
                    1,
                    60)));

    var report = service.getTrend(12L, 2);

    assertThat(report.sampledExecutions()).isEqualTo(3);
    assertThat(report.daily()).hasSize(2);
    var first = report.daily().get(0);
    assertThat(first.executions()).isEqualTo(2);
    assertThat(first.dryRunExecutions()).isEqualTo(1);
    assertThat(first.executedRuns()).isEqualTo(1);
    assertThat(first.statisticsSyncRatePercent()).isEqualByComparingTo("80.00");
    assertThat(first.analyticsReadyRatePercent()).isEqualByComparingTo("80.00");
    var latest = report.latestDay();
    assertThat(latest.partialFailure()).isEqualTo(1);
    assertThat(latest.statisticsSyncRatePercent()).isEqualByComparingTo("40.00");
    assertThat(latest.averageDurationSeconds()).isEqualByComparingTo("90.00");
  }

  @Test
  void capsDaysAndRejectsInvalidSeason() {
    assertThatThrownBy(() -> service.getTrend(12L, 366))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.getTrend(0L, 30)).isInstanceOf(IllegalArgumentException.class);
  }

  private SeasonDataQualityExecution execution(
      Instant startedAt,
      boolean dryRun,
      SeasonDataQualityExecutionStatus status,
      int statisticsCandidates,
      int statisticsSynchronized,
      int statisticsFailed,
      int analyticsCandidates,
      int analyticsReady,
      int analyticsFailed,
      long durationSeconds) {
    SeasonDataQualityExecution execution =
        new SeasonDataQualityExecution(
            "group", 12L, Provider.SOFASCORE, dryRun, 100, 1, null, startedAt);
    execution.complete(
        status,
        statisticsCandidates,
        statisticsSynchronized,
        statisticsFailed,
        analyticsCandidates,
        analyticsReady,
        0,
        analyticsFailed,
        "{}",
        startedAt.plusSeconds(durationSeconds));
    return execution;
  }
}
