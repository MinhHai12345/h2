package com.h2football.module.ingestion.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.application.SeasonMatchStatisticsCoverageApplicationService;
import com.h2football.module.identity.application.ExternalIdentityService;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.identity.domain.model.ResourceType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonHistoricalMatchStatisticsBackfillApplicationServiceTest {
  private SeasonMatchStatisticsCoverageApplicationService coverage;
  private ExternalIdentityService identities;
  private SofaScoreMatchStatisticsIngestionService statistics;
  private SeasonHistoricalMatchStatisticsBackfillApplicationService service;

  @BeforeEach
  void setUp() {
    coverage = mock(SeasonMatchStatisticsCoverageApplicationService.class);
    identities = mock(ExternalIdentityService.class);
    statistics = mock(SofaScoreMatchStatisticsIngestionService.class);
    service =
        new SeasonHistoricalMatchStatisticsBackfillApplicationService(
            coverage, identities, statistics);
  }

  @Test
  void dryRunListsCandidatesWithoutCallingProviderIngestion() {
    var report = coverageReport(2);
    when(coverage.assess(7L, Provider.SOFASCORE)).thenReturn(report);
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 11L))
        .thenReturn(Optional.of("9011"));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 12L))
        .thenReturn(Optional.empty());

    var result = service.backfill(7L, Provider.SOFASCORE, 200, true);

    assertThat(result.dryRun()).isTrue();
    assertThat(result.candidatesSelected()).isEqualTo(2);
    assertThat(result.matches().get(0).status()).isEqualTo("READY_TO_SYNC");
    assertThat(result.matches().get(0).sofaScoreEventId()).isEqualTo(9011L);
    assertThat(result.matches().get(1).status()).isEqualTo("MISSING_PROVIDER_IDENTITY");
    assertThat(result.missingProviderMappings()).isEqualTo(1);
    verifyNoInteractions(statistics);
    verify(coverage, times(1)).assess(7L, Provider.SOFASCORE);
  }

  @Test
  void synchronizesCandidatesIndependentlyAndReassessesCoverage() {
    var before = coverageReport(2);
    var after = coverageReport(1);
    when(coverage.assess(7L, Provider.SOFASCORE)).thenReturn(before, after);
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 11L))
        .thenReturn(Optional.of("9011"));
    when(identities.findExternalId(ResourceType.MATCH, Provider.SOFASCORE, 12L))
        .thenReturn(Optional.of("9012"));
    when(statistics.sync(9011L))
        .thenReturn(
            new SofaScoreMatchStatisticsIngestionService.StatisticsSyncResult(9011L, 11L, 24, 24));
    when(statistics.sync(9012L))
        .thenThrow(new IllegalStateException("Provider temporarily unavailable"));

    var result = service.backfill(7L, Provider.SOFASCORE, 200, false);

    assertThat(result.matchesSynchronized()).isEqualTo(1);
    assertThat(result.failedMatches()).isEqualTo(1);
    assertThat(result.remainingMatchesMissingExpectedGoals()).isEqualTo(1);
    assertThat(result.coverageAfter()).isSameAs(after);
    assertThat(result.matches()).extracting("status").containsExactly("SYNCHRONIZED", "FAILED");
    verify(statistics).sync(9011L);
    verify(statistics).sync(9012L);
    verify(coverage, times(2)).assess(7L, Provider.SOFASCORE);
  }

  @Test
  void validatesSeasonProviderAndBatchLimit() {
    assertThatThrownBy(() -> service.backfill(0L, Provider.SOFASCORE, 10, true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.backfill(7L, Provider.UNDERSTAT, 10, true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.backfill(7L, Provider.SOFASCORE, 501, true))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(coverage);
  }

  private SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage coverageReport(
      int missingCount) {
    var missingMatches =
        java.util.stream.LongStream.rangeClosed(11, 10 + missingCount)
            .mapToObj(
                id ->
                    new SeasonMatchStatisticsCoverageApplicationService.MatchStatisticsCoverage(
                        id,
                        "Home " + id,
                        "Away " + id,
                        Instant.parse("2026-11-01T15:00:00Z"),
                        true,
                        true,
                        false))
            .toList();
    return new SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage(
        7L,
        Provider.SOFASCORE,
        20,
        20,
        0,
        20 - missingCount,
        missingCount,
        20 - missingCount,
        missingCount,
        0,
        missingCount,
        BigDecimal.valueOf((20 - missingCount) * 5L).setScale(2),
        BigDecimal.valueOf((20 - missingCount) * 5L).setScale(2),
        missingMatches);
  }
}
