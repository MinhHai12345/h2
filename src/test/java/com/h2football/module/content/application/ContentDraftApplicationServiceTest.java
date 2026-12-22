package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.h2football.module.publication.application.EditorialStrategyProfileService;
import com.h2football.module.publication.domain.model.EditorialStrategyProfileStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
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
  void returnsOnlyNeedsReviewDraftsWithRequestedLimit() {
    ContentDraft reviewDraft = mock(ContentDraft.class);
    when(drafts.findAllByStatusOrderByCreatedAtAsc(
            ContentDraftStatus.NEEDS_REVIEW, PageRequest.of(0, 10)))
        .thenReturn(new PageImpl<>(java.util.List.of(reviewDraft)));

    assertThat(service.findReviewQueue(10)).containsExactly(reviewDraft);
  }

  @Test
  void rejectsInvalidReviewQueueLimits() {
    assertThatThrownBy(() -> service.findReviewQueue(0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.findReviewQueue(101))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void generatesVietnamesePreviewWithEvidenceFromPersistedAnalytics() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            "poisson-ema-player-impact-v2",
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getStatus()).isEqualTo(ContentDraftStatus.GENERATED);
    assertThat(result.getBody()).contains("Premier League", "Home FC vs Away FC", "1.65 - 1.10");
    assertThat(result.getModelVersion()).isEqualTo("poisson-ema-player-impact-v2");
    assertThat(result.getEvidence()).hasSize(11);
    assertThat(result.getEvidence())
        .allSatisfy(
            item -> {
              assertThat(item.getSourceType()).isEqualTo("MATCH_ANALYTICS");
              assertThat(item.getSourceField()).isNotBlank();
              assertThat(item.getSourceValue()).isNotBlank();
            });
  }

  @Test
  void returnsExistingDraftForSameGenerationKey() {
    MatchAnalytics snapshot = readyAnalytics();
    ContentDraft existing = mock(ContentDraft.class);
    when(existing.getAnalyticsComputedAt()).thenReturn(snapshot.getComputedAt());
    when(existing.getStrategyProfileVersion()).thenReturn(null);
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            "poisson-ema-player-impact-v2",
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.of(existing));

    assertThat(service.generate(100L, Provider.SOFASCORE)).isSameAs(existing);
    verify(drafts, never()).save(any(ContentDraft.class));
  }

  @Test
  void createsNewRevisionWhenAnalyticsSnapshotChangesAndPreservesApprovedRevision() {
    MatchAnalytics snapshot = readyAnalytics();
    ContentDraft approved =
        new ContentDraft(
            match,
            snapshot,
            Provider.SOFASCORE,
            ContentDraftStatus.GENERATED,
            "Original title",
            "Original reviewed content",
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION,
            1);
    approved.submitForReview();
    approved.approve("editor", Instant.parse("2026-12-07T09:30:00Z"), "Approved");
    ReflectionTestUtils.setField(approved, "id", 700L);

    Instant refreshedAt = Instant.parse("2026-12-07T10:00:00Z");
    ReflectionTestUtils.setField(snapshot, "computedAt", refreshedAt);
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.of(approved));
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft revision = service.generate(100L, Provider.SOFASCORE);

    assertThat(revision.getRevision()).isEqualTo(2);
    assertThat(revision.getAnalyticsComputedAt()).isEqualTo(refreshedAt);
    assertThat(revision.getStatus()).isEqualTo(ContentDraftStatus.GENERATED);
    assertThat(revision.getAnalytics()).isSameAs(snapshot);
    assertThat(approved.getRevision()).isEqualTo(1);
    assertThat(approved.getStatus()).isEqualTo(ContentDraftStatus.APPROVED);
    assertThat(approved.getTitle()).isEqualTo("Original title");
    assertThat(approved.getBody()).isEqualTo("Original reviewed content");
  }

  @Test
  void storesBlockedDraftWhenAnalyticsAreInsufficient() {
    MatchAnalytics insufficient =
        new MatchAnalytics(
            match,
            Provider.SOFASCORE,
            MatchAnalyticsStatus.INSUFFICIENT_DATA,
            null,
            null,
            new BigDecimal("0.4"),
            new BigDecimal("0.5"),
            null,
            null,
            null,
            null,
            null,
            null,
            2,
            2,
            "poisson-ema-player-impact-v2",
            "Missing historical xG",
            Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(insufficient, "id", 501L);
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(insufficient));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            "poisson-ema-player-impact-v2",
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getStatus()).isEqualTo(ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA);
    assertThat(result.getBody()).contains("Chưa đủ dữ liệu");
    assertThat(result.getEvidence()).isEmpty();
  }

  @Test
  void appliesActiveStrategyContextAndPersistsItsVersion() throws Exception {
    MatchAnalytics snapshot = readyAnalytics();
    EditorialStrategyProfileService strategyProfiles = mock(EditorialStrategyProfileService.class);
    var context =
        new ObjectMapper()
            .readTree(
                """
        {
          "sufficientEvidence": true,
          "pillars": [
            {
              "pillarType": "EXPECTED_GOALS",
              "sampleSizeQualified": true,
              "suggestedNextAction": "Giải thích xG bằng biểu đồ."
            },
            {
              "pillarType": "FORM_COMPARISON",
              "sampleSizeQualified": false,
              "suggestedNextAction": "Chưa đủ mẫu."
            }
          ]
        }
        """);
    when(strategyProfiles.findActive())
        .thenReturn(
            Optional.of(
                new EditorialStrategyProfileService.ProfileResponse(
                    17L,
                    EditorialStrategyProfileStatus.ACTIVE,
                    Instant.parse("2026-12-01T00:00:00Z"),
                    Instant.parse("2026-12-08T00:00:00Z"),
                    5,
                    context,
                    "editor",
                    Instant.parse("2026-12-08T08:00:00Z"))));
    service =
        new ContentDraftApplicationService(
            analytics,
            drafts,
            Clock.fixed(Instant.parse("2026-12-08T09:00:00Z"), ZoneOffset.UTC),
            strategyProfiles);
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getStrategyProfileVersion()).isEqualTo(17L);
    assertThat(result.getStrategyGuidance())
        .contains("EXPECTED_GOALS", "Giải thích xG bằng biểu đồ.")
        .doesNotContain("FORM_COMPARISON", "Chưa đủ mẫu.");
    assertThat(result.getBody()).doesNotContain("strategy profile", "Giải thích xG bằng biểu đồ.");
    verify(strategyProfiles).findActive();
  }

  @Test
  void createsNewRevisionWhenActiveStrategyVersionChanges() throws Exception {
    MatchAnalytics snapshot = readyAnalytics();
    ContentDraft existing = mock(ContentDraft.class);
    when(existing.getAnalyticsComputedAt()).thenReturn(snapshot.getComputedAt());
    when(existing.getStrategyProfileVersion()).thenReturn(16L);
    when(existing.getRevision()).thenReturn(1);
    EditorialStrategyProfileService strategyProfiles = mock(EditorialStrategyProfileService.class);
    var context =
        new ObjectMapper()
            .readTree(
                """
        {"sufficientEvidence": false, "pillars": []}
        """);
    when(strategyProfiles.findActive())
        .thenReturn(
            Optional.of(
                new EditorialStrategyProfileService.ProfileResponse(
                    17L,
                    EditorialStrategyProfileStatus.ACTIVE,
                    Instant.parse("2026-12-01T00:00:00Z"),
                    Instant.parse("2026-12-08T00:00:00Z"),
                    5,
                    context,
                    "editor",
                    Instant.parse("2026-12-08T08:00:00Z"))));
    service =
        new ContentDraftApplicationService(analytics, drafts, Clock.systemUTC(), strategyProfiles);
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.of(existing));
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getRevision()).isEqualTo(2);
    assertThat(result.getStrategyProfileVersion()).isEqualTo(17L);
  }

  @Test
  void usesLlmEditorialCopyWhenAllPersistedEvidenceIsPreserved() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    AtomicReference<ContentGenerationProvider.GenerationRequest> captured = new AtomicReference<>();
    ContentGenerationProvider provider =
        request -> {
          captured.set(request);
          return new ContentGenerationProvider.GeneratedContent(
              "Góc nhìn dữ liệu: Home FC vs Away FC",
              "Biên tập bởi mô hình ngôn ngữ.\\n\\n" + request.baselineBody(),
              "test-provider",
              "test-model");
        };
    service =
        new ContentDraftApplicationService(
            analytics, drafts, Clock.systemUTC(), null, List.of(provider));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getTitle()).isEqualTo("Góc nhìn dữ liệu: Home FC vs Away FC");
    assertThat(result.getBody())
        .startsWith("Biên tập bởi mô hình ngôn ngữ.")
        .contains("1.65 - 1.10", "48.0%", "76.20");
    assertThat(new ContentDraftQualityService().evaluate(result).passed()).isTrue();
    assertThat(captured.get().evidence())
        .anySatisfy(
            item -> {
              assertThat(item.key()).isEqualTo("home_win_probability");
              assertThat(item.value()).isEqualTo("48.0");
            });
  }

  @Test
  void fallsBackToDeterministicCopyWhenLlmRemovesEvidenceValues() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentGenerationProvider provider =
        request ->
            new ContentGenerationProvider.GeneratedContent(
                "Bản biên tập thiếu số liệu", "Một nội dung không có bằng chứng định lượng.",
                "test-provider", "test-model");
    service =
        new ContentDraftApplicationService(
            analytics, drafts, Clock.systemUTC(), null, List.of(provider));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getTitle()).contains("Nhận định trước trận");
    assertThat(result.getBody()).contains("1.65 - 1.10", "76.20");
    assertThat(new ContentDraftQualityService().evaluate(result).passed()).isTrue();
  }

  @Test
  void fallsBackWhenLlmIntroducesAnUnsupportedNumericClaim() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentGenerationProvider provider =
        request ->
            new ContentGenerationProvider.GeneratedContent(
                "Phân tích dữ liệu trận đấu",
                "Có 3 điểm đáng chú ý.\\n\\n" + request.baselineBody(),
                "test-provider",
                "test-model");
    service =
        new ContentDraftApplicationService(
            analytics, drafts, Clock.systemUTC(), null, List.of(provider));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getBody())
        .doesNotContain("Có 3 điểm đáng chú ý")
        .contains("1.65 - 1.10", "76.20");
    assertThat(new ContentDraftQualityService().evaluate(result).passed()).isTrue();
  }

  @Test
  void fallsBackToDeterministicCopyWhenProviderThrows() {
    MatchAnalytics snapshot = readyAnalytics();
    when(analytics.findByMatchIdAndProviderForUpdate(100L, Provider.SOFASCORE))
        .thenReturn(Optional.of(snapshot));
    when(drafts.findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
            100L,
            Provider.SOFASCORE,
            snapshot.getModelVersion(),
            ContentDraftApplicationService.TEMPLATE_VERSION))
        .thenReturn(Optional.empty());
    when(drafts.save(any(ContentDraft.class))).thenAnswer(invocation -> invocation.getArgument(0));

    ContentGenerationProvider provider =
        request -> {
          throw new IllegalStateException("provider unavailable");
        };
    service =
        new ContentDraftApplicationService(
            analytics, drafts, Clock.systemUTC(), null, List.of(provider));

    ContentDraft result = service.generate(100L, Provider.SOFASCORE);

    assertThat(result.getBody()).contains("1.65 - 1.10", "76.20");
    assertThat(new ContentDraftQualityService().evaluate(result).passed()).isTrue();
  }

  private MatchAnalytics readyAnalytics() {
    MatchAnalytics result =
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
            Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(result, "id", 500L);
    return result;
  }
}
