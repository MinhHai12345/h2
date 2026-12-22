package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.ingestion.application.SeasonHistoricalMatchStatisticsBackfillApplicationService;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonAnalyticsDataQualityRemediationApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
  private SeasonMatchStatisticsCoverageApplicationService coverage;
  private SeasonHistoricalMatchStatisticsBackfillApplicationService backfill;
  private MatchRepository matches;
  private MatchAnalyticsRepository analytics;
  private MatchAnalyticsApplicationService matchAnalytics;
  private SeasonAnalyticsDataQualityRemediationApplicationService service;

  @BeforeEach
  void setUp() {
    coverage = mock(SeasonMatchStatisticsCoverageApplicationService.class);
    backfill = mock(SeasonHistoricalMatchStatisticsBackfillApplicationService.class);
    matches = mock(MatchRepository.class);
    analytics = mock(MatchAnalyticsRepository.class);
    matchAnalytics = mock(MatchAnalyticsApplicationService.class);
    service =
        new SeasonAnalyticsDataQualityRemediationApplicationService(
            coverage,
            backfill,
            matches,
            analytics,
            matchAnalytics,
            Clock.fixed(NOW, ZoneOffset.UTC));
    when(coverage.assess(5L, Provider.SOFASCORE)).thenReturn(coverageReport());
  }

  @Test
  void dryRunPreviewsStatisticsAndOnlyNonReadyUpcomingAnalyticsWithoutMutations() {
    when(backfill.backfill(5L, Provider.SOFASCORE, 100, true)).thenReturn(backfillResult(true));
    List<Match> seasonMatches = List.of(upcoming(1L), upcoming(2L), finishedMissingScore(3L));
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(5L)).thenReturn(seasonMatches);
    List<MatchAnalytics> analyticsRows = List.of(readyAnalytics(1L));
    when(analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(analyticsRows);

    var result = service.remediate(5L, Provider.SOFASCORE, 100, true);

    assertThat(result.dryRun()).isTrue();
    assertThat(result.analyticsCandidates()).extracting("matchId").containsExactly(2L);
    assertThat(result.analyticsMatchesAttempted()).isZero();
    assertThat(result.finishedMatchesMissingScores()).isEqualTo(1);
    verifyNoInteractions(matchAnalytics);
    verify(backfill).backfill(5L, Provider.SOFASCORE, 100, true);
  }

  @Test
  void executionBackfillsThenRebuildsOnlyMissingOrInsufficientUpcomingAnalytics() {
    when(backfill.backfill(5L, Provider.SOFASCORE, 100, false)).thenReturn(backfillResult(false));
    List<Match> seasonMatches = List.of(upcoming(1L), upcoming(2L), finishedMissingScore(3L));
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(5L)).thenReturn(seasonMatches);
    List<MatchAnalytics> analyticsRows = List.of(readyAnalytics(1L));
    when(analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(analyticsRows);
    MatchAnalytics rebuilt = mock(MatchAnalytics.class);
    when(rebuilt.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(rebuilt.getComputedAt()).thenReturn(NOW);
    when(matchAnalytics.rebuild(2L, Provider.SOFASCORE)).thenReturn(rebuilt);

    var result = service.remediate(5L, Provider.SOFASCORE, 100, false);

    assertThat(result.analyticsMatchesAttempted()).isEqualTo(1);
    assertThat(result.analyticsReady()).isEqualTo(1);
    assertThat(result.analyticsFailed()).isZero();
    verify(matchAnalytics).rebuild(2L, Provider.SOFASCORE);
    verify(matchAnalytics, never()).rebuild(1L, Provider.SOFASCORE);
    verify(matchAnalytics, never()).rebuild(3L, Provider.SOFASCORE);
    verify(coverage, times(2)).assess(5L, Provider.SOFASCORE);
  }

  @Test
  void continuesAfterAnAnalyticsRebuildFailure() {
    when(backfill.backfill(5L, Provider.SOFASCORE, 100, false)).thenReturn(backfillResult(false));
    List<Match> seasonMatches = List.of(upcoming(1L), upcoming(2L));
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(5L)).thenReturn(seasonMatches);
    when(analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
            5L, Provider.SOFASCORE))
        .thenReturn(List.of());
    when(matchAnalytics.rebuild(1L, Provider.SOFASCORE))
        .thenThrow(new IllegalStateException("history not ready"));
    MatchAnalytics ready = mock(MatchAnalytics.class);
    when(ready.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(ready.getComputedAt()).thenReturn(NOW);
    when(matchAnalytics.rebuild(2L, Provider.SOFASCORE)).thenReturn(ready);

    var result = service.remediate(5L, Provider.SOFASCORE, 100, false);

    assertThat(result.analyticsFailed()).isEqualTo(1);
    assertThat(result.analyticsReady()).isEqualTo(1);
    assertThat(result.analyticsResults()).extracting("status").containsExactly("FAILED", "READY");
  }

  @Test
  void validatesProviderAndLimitBeforeCallingDependencies() {
    assertThatThrownBy(() -> service.remediate(5L, Provider.UNDERSTAT, 10, true))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.remediate(5L, Provider.SOFASCORE, 501, true))
        .isInstanceOf(IllegalArgumentException.class);
    verifyNoInteractions(coverage, backfill, matches, analytics, matchAnalytics);
  }

  private SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage
      coverageReport() {
    return new SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage(
        5L,
        Provider.SOFASCORE,
        10,
        10,
        0,
        8,
        2,
        8,
        2,
        0,
        2,
        new BigDecimal("80.00"),
        new BigDecimal("80.00"),
        List.of());
  }

  private SeasonHistoricalMatchStatisticsBackfillApplicationService.BackfillResult backfillResult(
      boolean dryRun) {
    return new SeasonHistoricalMatchStatisticsBackfillApplicationService.BackfillResult(
        5L,
        Provider.SOFASCORE,
        dryRun,
        2,
        2,
        dryRun ? 0 : 2,
        0,
        0,
        0,
        coverageReport(),
        coverageReport(),
        List.of());
  }

  private Match upcoming(Long id) {
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(id);
    when(match.getStatus()).thenReturn(MatchStatus.NOT_STARTED);
    when(match.getKickoffAt()).thenReturn(NOW.plusSeconds(3600));
    var home = mock(com.h2football.module.masterdata.domain.model.Team.class);
    var away = mock(com.h2football.module.masterdata.domain.model.Team.class);
    when(home.getName()).thenReturn("Home " + id);
    when(away.getName()).thenReturn("Away " + id);
    when(match.getHomeTeam()).thenReturn(home);
    when(match.getAwayTeam()).thenReturn(away);
    return match;
  }

  private Match finishedMissingScore(Long id) {
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(id);
    when(match.getStatus()).thenReturn(MatchStatus.FINISHED);
    when(match.getHomeScore()).thenReturn(null);
    when(match.getAwayScore()).thenReturn(1);
    return match;
  }

  private MatchAnalytics readyAnalytics(Long matchId) {
    MatchAnalytics analytics = mock(MatchAnalytics.class);
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(matchId);
    when(analytics.getMatch()).thenReturn(match);
    when(analytics.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    return analytics;
  }
}
