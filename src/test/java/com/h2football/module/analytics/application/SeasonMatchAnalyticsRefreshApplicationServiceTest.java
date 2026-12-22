package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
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

class SeasonMatchAnalyticsRefreshApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

  private MatchRepository matches;
  private MatchAnalyticsApplicationService analytics;
  private SeasonMatchAnalyticsRefreshApplicationService service;

  @BeforeEach
  void setUp() {
    matches = mock(MatchRepository.class);
    analytics = mock(MatchAnalyticsApplicationService.class);
    service =
        new SeasonMatchAnalyticsRefreshApplicationService(
            matches, analytics, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void rebuildsOnlyFutureNotStartedMatchesAndReportsPartialFailures() {
    Match upcomingReady = match(1L, "2026-12-08T10:00:00Z", MatchStatus.NOT_STARTED);
    Match upcomingInsufficient = match(2L, "2026-12-09T10:00:00Z", MatchStatus.NOT_STARTED);
    Match started = match(3L, "2026-12-07T09:00:00Z", MatchStatus.IN_PROGRESS);
    Match finished = match(4L, "2026-12-06T09:00:00Z", MatchStatus.FINISHED);
    Match staleScheduled = match(5L, "2026-12-07T09:30:00Z", MatchStatus.NOT_STARTED);
    Match cancelled = match(6L, "2026-12-10T09:00:00Z", MatchStatus.CANCELED);
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(9L))
        .thenReturn(
            List.of(
                finished,
                staleScheduled,
                started,
                upcomingReady,
                upcomingInsufficient,
                cancelled));

    MatchAnalytics ready = mock(MatchAnalytics.class);
    when(ready.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(ready.getComputedAt()).thenReturn(NOW);
    MatchAnalytics insufficient = mock(MatchAnalytics.class);
    when(insufficient.getStatus()).thenReturn(MatchAnalyticsStatus.INSUFFICIENT_DATA);
    when(insufficient.getComputedAt()).thenReturn(NOW);
    when(insufficient.getInsufficientDataReason()).thenReturn("Missing historical xG");
    when(analytics.rebuild(1L, Provider.SOFASCORE)).thenReturn(ready);
    when(analytics.rebuild(2L, Provider.SOFASCORE)).thenReturn(insufficient);

    var result = service.rebuildUpcoming(9L, Provider.SOFASCORE);

    assertThat(result.attemptedMatches()).isEqualTo(2);
    assertThat(result.readyMatches()).isEqualTo(1);
    assertThat(result.insufficientDataMatches()).isEqualTo(1);
    assertThat(result.failedMatches()).isZero();
    assertThat(result.matches()).extracting("matchId").containsExactly(1L, 2L);
    verify(analytics).rebuild(1L, Provider.SOFASCORE);
    verify(analytics).rebuild(2L, Provider.SOFASCORE);
    verify(analytics, never()).rebuild(3L, Provider.SOFASCORE);
    verify(analytics, never()).rebuild(4L, Provider.SOFASCORE);
    verify(analytics, never()).rebuild(5L, Provider.SOFASCORE);
    verify(analytics, never()).rebuild(6L, Provider.SOFASCORE);
  }

  @Test
  void continuesRefreshingRemainingMatchesWhenOneMatchFails() {
    Match first = match(1L, "2026-12-08T10:00:00Z", MatchStatus.NOT_STARTED);
    Match second = match(2L, "2026-12-09T10:00:00Z", MatchStatus.NOT_STARTED);
    when(matches.findAllBySeasonIdOrderByKickoffAtAsc(9L)).thenReturn(List.of(first, second));
    when(analytics.rebuild(1L, Provider.SOFASCORE))
        .thenThrow(new IllegalStateException("statistics unavailable"));
    MatchAnalytics ready = mock(MatchAnalytics.class);
    when(ready.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(ready.getComputedAt()).thenReturn(NOW);
    when(analytics.rebuild(2L, Provider.SOFASCORE)).thenReturn(ready);

    var result = service.rebuildUpcoming(9L, Provider.SOFASCORE);

    assertThat(result.attemptedMatches()).isEqualTo(2);
    assertThat(result.readyMatches()).isEqualTo(1);
    assertThat(result.failedMatches()).isEqualTo(1);
    assertThat(result.matches().get(0).status()).isEqualTo("FAILED");
    assertThat(result.matches().get(0).error()).isEqualTo("statistics unavailable");
    verify(analytics).rebuild(2L, Provider.SOFASCORE);
  }

  @Test
  void rejectsInvalidSeasonOrProvider() {
    org.assertj.core.api.Assertions.assertThatThrownBy(
            () -> service.rebuildUpcoming(0L, Provider.SOFASCORE))
        .isInstanceOf(IllegalArgumentException.class);
    org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.rebuildUpcoming(9L, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private Match match(Long id, String kickoff, MatchStatus status) {
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(id);
    when(match.getKickoffAt()).thenReturn(Instant.parse(kickoff));
    when(match.getStatus()).thenReturn(status);
    return match;
  }
}
