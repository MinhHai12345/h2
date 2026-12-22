package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonAnalyticsDataQualityApplicationServiceTest {
  private SeasonMatchStatisticsCoverageApplicationService statisticsCoverage;
  private MatchRepository matches;
  private MatchAnalyticsRepository analytics;
  private SeasonAnalyticsDataQualityApplicationService service;

  @BeforeEach
  void setUp() {
    statisticsCoverage = mock(SeasonMatchStatisticsCoverageApplicationService.class);
    matches = mock(MatchRepository.class);
    analytics = mock(MatchAnalyticsRepository.class);
    service =
        new SeasonAnalyticsDataQualityApplicationService(
            statisticsCoverage,
            matches,
            analytics,
            Clock.fixed(Instant.parse("2026-12-07T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void reportsIncompleteScoresMissingAnalyticsAndStatisticsCoverage() {
    Match complete = match(1L, MatchStatus.FINISHED, 2, 1, "Home A", "Away A");
    Match missingScore = match(2L, MatchStatus.FINISHED, null, 0, "Home B", "Away B");
    Match upcoming = match(3L, MatchStatus.NOT_STARTED, null, null, "Home C", "Away C");
    MatchAnalytics ready = analytics(complete, MatchAnalyticsStatus.READY);
    MatchAnalytics insufficient = analytics(upcoming, MatchAnalyticsStatus.INSUFFICIENT_DATA);

    when(statisticsCoverage.assess(7L, Provider.SOFASCORE))
        .thenReturn(
            new SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage(
                7L,
                Provider.SOFASCORE,
                2,
                1,
                1,
                0,
                1,
                0,
                1,
                1,
                1,
                new java.math.BigDecimal("0.00"),
                new java.math.BigDecimal("0.00"),
                List.of()));
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(7L))
        .thenReturn(List.of(complete, missingScore, upcoming));
    when(analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
            7L, Provider.SOFASCORE))
        .thenReturn(List.of(ready, insufficient));

    var result = service.assess(7L, Provider.SOFASCORE);

    assertThat(result.status())
        .isEqualTo(SeasonAnalyticsDataQualityApplicationService.DataQualityStatus.NEEDS_ATTENTION);
    assertThat(result.totalMatches()).isEqualTo(3);
    assertThat(result.finishedMatches()).isEqualTo(2);
    assertThat(result.finishedMatchesMissingScores()).isEqualTo(1);
    assertThat(result.matchesWithAnalytics()).isEqualTo(2);
    assertThat(result.readyAnalytics()).isEqualTo(1);
    assertThat(result.insufficientAnalytics()).isEqualTo(1);
    assertThat(result.matchesWithoutAnalytics()).isEqualTo(1);
    assertThat(result.blockers()).hasSize(4);
    assertThat(result.issues())
        .extracting("code")
        .contains("FINISHED_MATCH_MISSING_SCORE", "MATCH_ANALYTICS_NOT_GENERATED");
    assertThat(result.assessedAt()).isEqualTo(Instant.parse("2026-12-07T10:00:00Z"));
  }

  @Test
  void reportsInsufficientDataWhenSeasonHasNoEligibleFinishedMatches() {
    when(statisticsCoverage.assess(8L, Provider.SOFASCORE))
        .thenReturn(
            new SeasonMatchStatisticsCoverageApplicationService.SeasonStatisticsCoverage(
                8L,
                Provider.SOFASCORE,
                0,
                0,
                0,
                0,
                0,
                0,
                0,
                0,
                0,
                new java.math.BigDecimal("0.00"),
                new java.math.BigDecimal("0.00"),
                List.of()));
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(8L)).thenReturn(List.of());
    when(analytics.findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
            8L, Provider.SOFASCORE))
        .thenReturn(List.of());

    var result = service.assess(8L, Provider.SOFASCORE);

    assertThat(result.status())
        .isEqualTo(
            SeasonAnalyticsDataQualityApplicationService.DataQualityStatus.INSUFFICIENT_DATA);
    assertThat(result.blockers())
        .contains(
            "Season has no synchronized matches",
            "No finished matches with complete scores are available for historical statistics");
    assertThat(result.expectedGoalsCoveragePercentage()).isEqualByComparingTo("0.00");
    assertThat(result.analyticsCoveragePercentage()).isEqualByComparingTo("0.00");
  }

  private Match match(
      Long id,
      MatchStatus status,
      Integer homeScore,
      Integer awayScore,
      String homeName,
      String awayName) {
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(id);
    when(match.getStatus()).thenReturn(status);
    when(match.getHomeScore()).thenReturn(homeScore);
    when(match.getAwayScore()).thenReturn(awayScore);
    var home = mock(com.h2football.module.masterdata.domain.model.Team.class);
    var away = mock(com.h2football.module.masterdata.domain.model.Team.class);
    when(home.getName()).thenReturn(homeName);
    when(away.getName()).thenReturn(awayName);
    when(match.getHomeTeam()).thenReturn(home);
    when(match.getAwayTeam()).thenReturn(away);
    return match;
  }

  private MatchAnalytics analytics(Match match, MatchAnalyticsStatus status) {
    MatchAnalytics result = mock(MatchAnalytics.class);
    when(result.getMatch()).thenReturn(match);
    when(result.getStatus()).thenReturn(status);
    return result;
  }
}
