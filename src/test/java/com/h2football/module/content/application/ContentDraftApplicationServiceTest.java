package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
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
import org.springframework.test.util.ReflectionTestUtils;

class ContentDraftApplicationServiceTest {
  private MatchAnalyticsRepository analytics;
  private ContentDraftRepository drafts;
  private ContentDraftApplicationService service;
  private Match match;

  @BeforeEach
  void setUp() {
    analytics = mock(MatchAnalyticsRepository.class);
    drafts = mock(ContentDraftRepository.class);
    service = new ContentDraftApplicationService(analytics, drafts);

    Team home = mock(Team.class);
    Team away = mock(Team.class);
    when(home.getName()).thenReturn("Home FC");
    when(away.getName()).thenReturn("Away FC");
    League league = mock(League.class);
    when(league.getName()).thenReturn("Premier League");
    Season season = mock(Season.class);
    when(season.getLeague()).thenReturn(league);
    match = mock(Match.class);
    when(match.getId()).thenReturn(100L);
    when(match.getHomeTeam()).thenReturn(home);
    when(match.getAwayTeam()).thenReturn(away);
    when(match.getSeason()).thenReturn(season);
    when(match.getKickoffAt()).thenReturn(Instant.parse("2026-12-10T18:00:00Z"));
  }

  @Test
  void generatesVietnamesePreviewWithEvidenceFromPersistedAnalytics() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProvider(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findByMatchIdAndProviderAndModelVersionAndTemplateVersion(
        100L, Provider.SOFASCORE, "poisson-ema-player-impact-v2",
        ContentDraftApplicationService.TEMPLATE_VERSION)).thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getStatus()).isEqualTo(ContentDraftStatus.GENERATED);
    assertThat(result.getBody()).contains("Premier League", "Home FC vs Away FC", "1.65 - 1.10");
    assertThat(result.getModelVersion()).isEqualTo("poisson-ema-player-impact-v2");
    assertThat(result.getEvidence()).hasSize(9);
    assertThat(result.getEvidence()).allSatisfy(item -> {
      assertThat(item.getSourceType()).isEqualTo("MATCH_ANALYTICS");
      assertThat(item.getSourceField()).isNotBlank();
      assertThat(item.getSourceValue()).isNotBlank();
    });
  }

  @Test
  void returnsExistingDraftForSameGenerationKey() {
    MatchAnalytics snapshot = readyAnalytics();
    ContentDraft existing = mock(ContentDraft.class);
    when(analytics.findByMatchIdAndProvider(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findByMatchIdAndProviderAndModelVersionAndTemplateVersion(
        100L, Provider.SOFASCORE, "poisson-ema-player-impact-v2",
        ContentDraftApplicationService.TEMPLATE_VERSION)).thenReturn(Optional.of(existing));

    assertThat(service.generate(100L, Provider.SOFASCORE)).isSameAs(existing);
    verify(drafts, never()).save(any(ContentDraft.class));
  }

  @Test
  void storesBlockedDraftWhenAnalyticsAreInsufficient() {
    MatchAnalytics insufficient = new MatchAnalytics(
        match, Provider.SOFASCORE, MatchAnalyticsStatus.INSUFFICIENT_DATA,
        null, null, new BigDecimal("0.4"), new BigDecimal("0.5"),
        null, null, null, null, null, null, 2, 2,
        "poisson-ema-player-impact-v2", "Missing historical xG",
        Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(insufficient, "id", 501L);
    when(analytics.findByMatchIdAndProvider(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(insufficient));
    when(drafts.findByMatchIdAndProviderAndModelVersionAndTemplateVersion(
        100L, Provider.SOFASCORE, "poisson-ema-player-impact-v2",
        ContentDraftApplicationService.TEMPLATE_VERSION)).thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getStatus()).isEqualTo(ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA);
    assertThat(result.getBody()).contains("Chưa đủ dữ liệu");
    assertThat(result.getEvidence()).isEmpty();
  }

  private MatchAnalytics readyAnalytics() {
    MatchAnalytics result = new MatchAnalytics(
        match, Provider.SOFASCORE, MatchAnalyticsStatus.READY,
        new BigDecimal("1.65"), new BigDecimal("1.10"),
        new BigDecimal("0.72"), new BigDecimal("0.55"),
        new BigDecimal("0.48"), new BigDecimal("0.27"), new BigDecimal("0.25"),
        new BigDecimal("0.62"), new BigDecimal("0.58"), new BigDecimal("76.2"),
        5, 5, "poisson-ema-player-impact-v2", null,
        Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(result, "id", 500L);
    return result;
  }
}
