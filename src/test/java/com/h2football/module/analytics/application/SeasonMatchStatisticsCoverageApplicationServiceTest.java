package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.repository.SeasonRepository;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.match.domain.model.MatchStatus;
import com.h2football.module.match.domain.repository.MatchExpectedGoalsCoverageProjection;
import com.h2football.module.match.domain.repository.MatchRepository;
import com.h2football.module.match.domain.repository.MatchStatisticRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SeasonMatchStatisticsCoverageApplicationServiceTest {
  private SeasonRepository seasons;
  private MatchRepository matches;
  private MatchStatisticRepository statistics;
  private SeasonMatchStatisticsCoverageApplicationService service;

  @BeforeEach
  void setUp() {
    seasons = mock(SeasonRepository.class);
    matches = mock(MatchRepository.class);
    statistics = mock(MatchStatisticRepository.class);
    service = new SeasonMatchStatisticsCoverageApplicationService(seasons, matches, statistics);
    when(seasons.existsById(7L)).thenReturn(true);
  }

  @Test
  void reportsStatisticsAndExpectedGoalsCoverageWithoutTreatingZeroAsMissing() {
    Match complete = match(1L, 2, 1, "Home A", "Away A");
    Match missingAwayXg = match(2L, 0, 0, "Home B", "Away B");
    Match noStatistics = match(3L, 1, 3, "Home C", "Away C");
    Match missingScore = match(4L, null, 1, "Home D", "Away D");
    Match scheduled = match(5L, null, null, "Home E", "Away E");
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(7L))
        .thenReturn(List.of(complete, missingAwayXg, noStatistics, missingScore, scheduled));

    MatchExpectedGoalsCoverageProjection completeRow = row(1L, "0.00", "1.25");
    MatchExpectedGoalsCoverageProjection partialRow = row(2L, "0.80", null);
    when(statistics.findExpectedGoalsCoverageByMatchIds(
            anyList(), eq(Provider.SOFASCORE), eq("ALL"), eq("expectedGoals")))
        .thenReturn(List.of(completeRow, partialRow));

    var result = service.assess(7L, Provider.SOFASCORE);

    assertThat(result.finishedMatches()).isEqualTo(4);
    assertThat(result.eligibleFinishedMatches()).isEqualTo(3);
    assertThat(result.finishedMatchesMissingScores()).isEqualTo(1);
    assertThat(result.matchesWithAnyStatistics()).isEqualTo(2);
    assertThat(result.matchesWithoutStatistics()).isEqualTo(1);
    assertThat(result.matchesWithExpectedGoalsForBothTeams()).isEqualTo(1);
    assertThat(result.missingHomeExpectedGoals()).isEqualTo(1);
    assertThat(result.missingAwayExpectedGoals()).isEqualTo(2);
    assertThat(result.matchesMissingExpectedGoals()).isEqualTo(2);
    assertThat(result.statisticsCoveragePercentage()).isEqualByComparingTo("66.67");
    assertThat(result.expectedGoalsCoveragePercentage()).isEqualByComparingTo("33.33");
    assertThat(result.incompleteMatches()).extracting("matchId").containsExactly(2L, 3L);
    assertThat(result.incompleteMatches().get(0).hasAnyStatistics()).isTrue();
    assertThat(result.incompleteMatches().get(1).hasAnyStatistics()).isFalse();
  }

  @Test
  void returnsZeroPercentWhenSeasonHasNoEligibleFinishedMatches() {
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(7L)).thenReturn(List.of());

    var result = service.assess(7L, Provider.SOFASCORE);

    assertThat(result.eligibleFinishedMatches()).isZero();
    assertThat(result.statisticsCoveragePercentage()).isEqualByComparingTo("0.00");
    assertThat(result.expectedGoalsCoveragePercentage()).isEqualByComparingTo("0.00");
    verifyNoInteractions(statistics);
  }

  @Test
  void rejectsInvalidOrUnknownSeason() {
    assertThatThrownBy(() -> service.assess(0L, Provider.SOFASCORE))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.assess(7L, null)).isInstanceOf(IllegalArgumentException.class);
    when(seasons.existsById(99L)).thenReturn(false);
    assertThatThrownBy(() -> service.assess(99L, Provider.SOFASCORE))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("Unknown season");
  }

  private Match match(Long id, Integer homeScore, Integer awayScore, String home, String away) {
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(id);
    when(match.getStatus())
        .thenReturn(
            homeScore == null && awayScore == null
                ? MatchStatus.NOT_STARTED
                : MatchStatus.FINISHED);
    when(match.getHomeScore()).thenReturn(homeScore);
    when(match.getAwayScore()).thenReturn(awayScore);
    var homeTeam = mock(com.h2football.module.masterdata.domain.model.Team.class);
    var awayTeam = mock(com.h2football.module.masterdata.domain.model.Team.class);
    when(homeTeam.getName()).thenReturn(home);
    when(awayTeam.getName()).thenReturn(away);
    when(match.getHomeTeam()).thenReturn(homeTeam);
    when(match.getAwayTeam()).thenReturn(awayTeam);
    when(match.getKickoffAt()).thenReturn(Instant.parse("2026-11-01T15:00:00Z"));
    return match;
  }

  private MatchExpectedGoalsCoverageProjection row(Long id, String home, String away) {
    MatchExpectedGoalsCoverageProjection projection =
        mock(MatchExpectedGoalsCoverageProjection.class);
    when(projection.getMatchId()).thenReturn(id);
    when(projection.getHomeExpectedGoals()).thenReturn(home == null ? null : new BigDecimal(home));
    when(projection.getAwayExpectedGoals()).thenReturn(away == null ? null : new BigDecimal(away));
    return projection;
  }
}
