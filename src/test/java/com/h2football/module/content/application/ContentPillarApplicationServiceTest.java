package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.match.domain.model.Match;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContentPillarApplicationServiceTest {
  private MatchAnalyticsRepository analytics;
  private ContentPillarApplicationService service;

  @BeforeEach
  void setUp() {
    analytics = mock(MatchAnalyticsRepository.class);
    service = new ContentPillarApplicationService(analytics);
  }

  @Test
  void createsOnlyPillarsSupportedByAvailableAnalyticsAndIncludesEvidence() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProvider(77L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));

    var result = service.findPillars(77L, Provider.SOFASCORE);

    assertThat(result)
        .extracting(ContentPillarApplicationService.ContentPillar::pillarType)
        .containsExactlyInAnyOrder(
            "EXPECTED_GOALS",
            "FORM_COMPARISON",
            "OUTCOME_DISTRIBUTION",
            "GOALS_PROFILE",
            "MATCH_ATTRACTIVENESS");
    assertThat(result)
        .allSatisfy(
            pillar -> {
              assertThat(pillar.priorityScore()).isBetween(1, 100);
              assertThat(pillar.evidence()).isNotEmpty();
              assertThat(pillar.modelVersion()).isEqualTo("poisson-ema-v2");
              assertThat(pillar.matchId()).isEqualTo(77L);
            });
  }

  @Test
  void returnsNoPillarsWhenAnalyticsAreNotReady() {
    MatchAnalytics snapshot = mock(MatchAnalytics.class);
    when(snapshot.getStatus()).thenReturn(MatchAnalyticsStatus.INSUFFICIENT_DATA);
    when(analytics.findByMatchIdAndProvider(77L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));

    assertThat(service.findPillars(77L, Provider.SOFASCORE)).isEmpty();
  }

  @Test
  void omitsPillarsWhenRequiredFieldsAreMissing() {
    MatchAnalytics snapshot = mock(MatchAnalytics.class);
    when(snapshot.getStatus()).thenReturn(MatchAnalyticsStatus.READY);
    when(analytics.findByMatchIdAndProvider(77L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));

    assertThat(service.findPillars(77L, Provider.SOFASCORE)).isEmpty();
  }

  @Test
  void rejectsInvalidIdentifiers() {
    assertThatThrownBy(() -> service.findPillars(0L, Provider.SOFASCORE))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.findPillars(77L, null))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private MatchAnalytics readyAnalytics() {
    Team home = mock(Team.class);
    Team away = mock(Team.class);
    when(home.getName()).thenReturn("Arsenal");
    when(away.getName()).thenReturn("Chelsea");
    League league = mock(League.class);
    when(league.getName()).thenReturn("Premier League");
    Season season = mock(Season.class);
    when(season.getLeague()).thenReturn(league);
    Match match = mock(Match.class);
    when(match.getId()).thenReturn(77L);
    when(match.getHomeTeam()).thenReturn(home);
    when(match.getAwayTeam()).thenReturn(away);
    when(match.getSeason()).thenReturn(season);

    return new MatchAnalytics(
        match,
        Provider.SOFASCORE,
        MatchAnalyticsStatus.READY,
        new BigDecimal("1.65"),
        new BigDecimal("1.10"),
        new BigDecimal("0.72"),
        new BigDecimal("0.55"),
        new BigDecimal("0.48"),
        new BigDecimal("0.27"),
        new BigDecimal("0.25"),
        new BigDecimal("0.62"),
        new BigDecimal("0.58"),
        new BigDecimal("76.2"),
        5,
        5,
        "poisson-ema-v2",
        null,
        Instant.parse("2026-12-08T00:00:00Z"));
  }
}
