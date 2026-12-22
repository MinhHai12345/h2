package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.match.domain.model.Match;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class EditorialOpportunityApplicationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T02:00:00Z");

  private MatchAnalyticsRepository analytics;
  private ContentDraftRepository drafts;
  private EditorialOpportunityApplicationService service;

  @BeforeEach
  void setUp() {
    analytics = mock(MatchAnalyticsRepository.class);
    drafts = mock(ContentDraftRepository.class);
    service =
        new EditorialOpportunityApplicationService(
            analytics, drafts, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void returnsReadyMatchesWithExplainablePriorityAndLoadsDraftsInOneBatch() {
    MatchAnalytics high = analytics(1L, "Arsenal", "Chelsea", "82.500", "2026-12-09T18:00:00Z");
    MatchAnalytics medium = analytics(2L, "Liverpool", "Everton", "62.000", "2026-12-09T20:00:00Z");
    when(analytics
            .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
                eq(Provider.SOFASCORE),
                any(),
                eq(NOW),
                eq(NOW.plusSeconds(7 * 24 * 60 * 60)),
                any(Pageable.class)))
        .thenReturn(List.of(high, medium));
    when(drafts.findAllByMatchIdInAndProviderAndModelVersionInAndTemplateVersionOrderByRevisionDesc(
            eq(List.of(1L, 2L)),
            eq(Provider.SOFASCORE),
            eq(List.of("poisson-ema-v2")),
            eq(ContentDraftApplicationService.TEMPLATE_VERSION)))
        .thenReturn(List.of());

    List<EditorialOpportunityApplicationService.EditorialOpportunity> result =
        service.findOpportunities(Provider.SOFASCORE, null, null, null);

    assertThat(result).hasSize(2);
    assertThat(result.get(0).matchId()).isEqualTo(1L);
    assertThat(result.get(0).attractivenessBand()).isEqualTo("HIGH");
    assertThat(result.get(0).nextAction()).isEqualTo("GENERATE_DRAFT");
    assertThat(result.get(0).editorialPriorityScore()).isGreaterThan(BigDecimal.ZERO);
    assertThat(result.get(0).priorityReasons()).contains("HIGH_MATCH_ATTRACTIVENESS");
    assertThat(result.get(1).attractivenessBand()).isEqualTo("MEDIUM");
    verify(drafts)
        .findAllByMatchIdInAndProviderAndModelVersionInAndTemplateVersionOrderByRevisionDesc(
            eq(List.of(1L, 2L)),
            eq(Provider.SOFASCORE),
            eq(List.of("poisson-ema-v2")),
            eq(ContentDraftApplicationService.TEMPLATE_VERSION));
  }

  @Test
  void kickoffUrgencyCanPrioritizeAnEarlierMatchOverAHigherAttractivenessMatch() {
    MatchAnalytics laterHighAttractiveness =
        analytics(1L, "Arsenal", "Chelsea", "95.000", "2026-12-15T02:00:00Z");
    MatchAnalytics imminent =
        analytics(2L, "Liverpool", "Everton", "70.000", "2026-12-08T08:00:00Z");
    when(analytics
            .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
                eq(Provider.SOFASCORE),
                any(),
                eq(NOW),
                eq(NOW.plusSeconds(31 * 24 * 60 * 60)),
                any(Pageable.class)))
        .thenReturn(List.of(laterHighAttractiveness, imminent));
    when(drafts.findAllByMatchIdInAndProviderAndModelVersionInAndTemplateVersionOrderByRevisionDesc(
            eq(List.of(1L, 2L)),
            eq(Provider.SOFASCORE),
            eq(List.of("poisson-ema-v2")),
            eq(ContentDraftApplicationService.TEMPLATE_VERSION)))
        .thenReturn(List.of());

    List<EditorialOpportunityApplicationService.EditorialOpportunity> result =
        service.findOpportunities(Provider.SOFASCORE, NOW, NOW.plusSeconds(31 * 24 * 60 * 60), 20);

    assertThat(result.get(0).matchId()).isEqualTo(2L);
    assertThat(result.get(0).priorityReasons()).contains("KICKOFF_WITHIN_24_HOURS");
    assertThat(result.get(0).editorialPriorityScore())
        .isGreaterThan(result.get(1).editorialPriorityScore());
  }

  @Test
  void returnsEmptyWithoutQueryingDraftsWhenThereAreNoAnalyticsCandidates() {
    when(analytics
            .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
                eq(Provider.SOFASCORE),
                any(),
                eq(NOW),
                eq(NOW.plusSeconds(7 * 24 * 60 * 60)),
                any(Pageable.class)))
        .thenReturn(List.of());

    assertThat(service.findOpportunities(Provider.SOFASCORE, null, null, null)).isEmpty();
  }

  @Test
  void rejectsInvalidWindowAndLimit() {
    assertThatThrownBy(
            () ->
                service.findOpportunities(
                    Provider.SOFASCORE, NOW.minusSeconds(1), NOW.plusSeconds(3600), 10))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(
            () -> service.findOpportunities(Provider.SOFASCORE, NOW, NOW.plusSeconds(3600), 101))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private MatchAnalytics analytics(
      Long id, String home, String away, String mai, String kickoffAt) {
    MatchAnalytics item = mock(MatchAnalytics.class);
    Match match = mock(Match.class);
    Season season = mock(Season.class);
    League league = mock(League.class);
    Team homeTeam = mock(Team.class);
    Team awayTeam = mock(Team.class);

    when(item.getMatch()).thenReturn(match);
    when(item.getProvider()).thenReturn(Provider.SOFASCORE);
    when(item.getModelVersion()).thenReturn("poisson-ema-v2");
    when(item.getComputedAt()).thenReturn(NOW.minusSeconds(60));
    when(item.getMatchAttractivenessIndex()).thenReturn(new BigDecimal(mai));
    when(match.getId()).thenReturn(id);
    when(match.getKickoffAt()).thenReturn(Instant.parse(kickoffAt));
    when(match.getSeason()).thenReturn(season);
    when(season.getLeague()).thenReturn(league);
    when(league.getName()).thenReturn("Premier League");
    when(match.getHomeTeam()).thenReturn(homeTeam);
    when(match.getAwayTeam()).thenReturn(awayTeam);
    when(homeTeam.getName()).thenReturn(home);
    when(awayTeam.getName()).thenReturn(away);
    return item;
  }
}
