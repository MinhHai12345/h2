package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.application.ContentDraftApplicationService;
import com.h2football.module.content.application.ContentDraftReadinessService;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.masterdata.domain.model.League;
import com.h2football.module.masterdata.domain.model.Season;
import com.h2football.module.masterdata.domain.model.Team;
import com.h2football.module.match.domain.model.Match;
import com.h2football.module.publication.application.PublicationStateService.BeginAttemptResult;
import com.h2football.module.publication.domain.model.Publication;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ContentPublicationPipelineTest {
  private static final Instant COMPUTED_AT = Instant.parse("2026-12-07T09:00:00Z");

  private MatchAnalyticsRepository analyticsRepository;
  private ContentDraftRepository draftRepository;
  private ContentDraftApplicationService drafts;
  private ContentDraftReadinessService readiness;
  private PublicationStateService publicationState;
  private TelegramPublisher telegram;
  private PublicationApplicationService publicationService;
  private ContentDraft draft;
  private Publication publication;

  @BeforeEach
  void setUp() {
    analyticsRepository = mock(MatchAnalyticsRepository.class);
    draftRepository = mock(ContentDraftRepository.class);
    drafts = new ContentDraftApplicationService(analyticsRepository, draftRepository);
    readiness =
        new ContentDraftReadinessService(
            new com.h2football.module.content.application.ContentDraftQualityService());
    publicationState = mock(PublicationStateService.class);
    telegram = mock(TelegramPublisher.class);
    publication = mock(Publication.class);
    publicationService =
        new PublicationApplicationService(
            draftRepository, readiness, publicationState, telegram, "@h2_channel");

    Team home = mock(Team.class);
    Team away = mock(Team.class);
    when(home.getName()).thenReturn("Home FC");
    when(away.getName()).thenReturn("Away FC");
    League league = mock(League.class);
    when(league.getName()).thenReturn("Premier League");
    Season season = mock(Season.class);
    when(season.getLeague()).thenReturn(league);
    Match match = mock(Match.class);
    when(match.getHomeTeam()).thenReturn(home);
    when(match.getAwayTeam()).thenReturn(away);
    when(match.getSeason()).thenReturn(season);
    when(match.getKickoffAt()).thenReturn(Instant.parse("2026-12-10T18:00:00Z"));

    MatchAnalytics snapshot =
        new MatchAnalytics(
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
            "poisson-ema-player-impact-v2",
            null,
            COMPUTED_AT);
    ReflectionTestUtils.setField(snapshot, "id", 500L);

    when(analyticsRepository.findByMatchIdAndProviderForUpdate(44L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(draftRepository
            .findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
                44L,
                Provider.SOFASCORE,
                "poisson-ema-player-impact-v2",
                ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(draftRepository.save(any(ContentDraft.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
  }

  @Test
  void generatesReviewsAndPublishesOnlyAfterEvidenceBackedDraftIsApproved() {
    draft = drafts.generate(44L, Provider.SOFASCORE);
    ReflectionTestUtils.setField(draft, "id", 25L);
    when(draftRepository.findById(25L)).thenReturn(Optional.of(draft));
    when(publicationState.beginAttempt(draft, "@h2_channel"))
        .thenReturn(new BeginAttemptResult(700L, 1, true));
    when(publicationState.get(700L)).thenReturn(publication);
    when(telegram.publish(anyString()))
        .thenReturn(new TelegramPublishResult(true, false, 901L, 200, null, "Telegram accepted"));

    assertThat(draft.getEvidence()).hasSize(11);
    assertThat(readiness.evaluate(draft).ready()).isFalse();
    assertThatThrownBy(() -> publicationService.publish(25L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Only approved drafts can be published");
    verify(publicationState, never()).beginAttempt(any(), anyString());
    verify(telegram, never()).publish(anyString());

    drafts.submitForReview(25L);
    assertThat(readiness.evaluate(draft).blockers()).contains("DRAFT_NOT_APPROVED");

    drafts.approve(25L, "editor@example.test", "Reviewed statistical evidence");
    assertThat(readiness.evaluate(draft).ready()).isTrue();

    Publication result = publicationService.publish(25L);

    assertThat(result).isSameAs(publication);
    verify(telegram).publish(anyString());
    verify(publicationState)
        .completeAttempt(
            org.mockito.ArgumentMatchers.eq(700L),
            org.mockito.ArgumentMatchers.eq(1),
            org.mockito.ArgumentMatchers.argThat(TelegramPublishResult::delivered));
  }
}
