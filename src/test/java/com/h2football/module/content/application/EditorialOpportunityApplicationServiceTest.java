package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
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
import java.util.Optional;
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
  void returnsReadyMatchesInRepositoryPriorityOrderAndSuggestsDraftGeneration() {
    MatchAnalytics high = analytics(1L, "Arsenal", "Chelsea", "82.500", "2026-12-09T18:00:00Z");
    MatchAnalytics medium = analytics(2L, "Liverpool", "Everton", "62.000", "2026-12-09T20:00:00Z");
    when(analytics
            .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
                org.mockito.ArgumentMatchers.eq(Provider.SOFASCORE),
                org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(NOW),
                org.mockito.ArgumentMatchers.eq(NOW.plusSeconds(7 * 24 * 60 * 60)),
                org.mockito.ArgumentMatchers.any(Pageable.class)))
        .thenReturn(List.of(high, medium));
    when(drafts
            .findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
                org.mockito.ArgumentMatchers.anyLong(),
                org.mockito.ArgumentMatchers.eq(Provider.SOFASCORE),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString()))
        .thenReturn(Optional.empty());

    List<EditorialOpportunityApplicationService.EditorialOpportunity> result =
        service.findOpportunities(Provider.SOFASCORE, null, null, null);

    assertThat(result).hasSize(2);
    assertThat(result.get(0).matchId()).isEqualTo(1L);
    assertThat(result.get(0).attractivenessBand()).isEqualTo("HIGH");
    assertThat(result.get(0).nextAction()).isEqualTo("GENERATE_DRAFT");
    assertThat(result.get(1).attractivenessBand()).isEqualTo("MEDIUM");
  }

  @Test
  void rejectsInvalidWindowAndLimit() {
    assertThatThrownBy(
            () -> service.findOpportunities(
                Provider.SOFASCORE, NOW.minusSeconds(1), NOW.plusSeconds(3600), 10))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(
            () -> service.findOpportunities(
                Provider.SOFASCORE, NOW, NOW.plusSeconds(3600), 101))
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
