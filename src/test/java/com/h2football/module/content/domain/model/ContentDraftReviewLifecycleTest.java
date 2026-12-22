package com.h2football.module.content.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ContentDraftReviewLifecycleTest {
  private static final Instant COMPUTED_AT = Instant.parse("2026-12-07T09:00:00Z");
  private static final Instant REVIEWED_AT = Instant.parse("2026-12-07T10:00:00Z");

  @Test
  void movesGeneratedDraftThroughReviewToApproved() {
    ContentDraft draft = readyDraft();
    draft.submitForReview();
    assertThat(draft.getStatus()).isEqualTo(ContentDraftStatus.NEEDS_REVIEW);

    draft.approve("editor@example.com", REVIEWED_AT, "Đã kiểm tra số liệu");

    assertThat(draft.getStatus()).isEqualTo(ContentDraftStatus.APPROVED);
    assertThat(draft.getReviewedBy()).isEqualTo("editor@example.com");
    assertThat(draft.getReviewedAt()).isEqualTo(REVIEWED_AT);
    assertThat(draft.getReviewNote()).isEqualTo("Đã kiểm tra số liệu");
  }

  @Test
  void requiresRejectionReasonAndPreventsInvalidTransitions() {
    ContentDraft draft = readyDraft();
    assertThatThrownBy(() -> draft.approve("editor", REVIEWED_AT, null))
        .isInstanceOf(IllegalStateException.class);
    draft.submitForReview();
    assertThatThrownBy(() -> draft.reject("editor", REVIEWED_AT, " "))
        .isInstanceOf(IllegalArgumentException.class);
    draft.reject("editor", REVIEWED_AT, "Evidence chưa đầy đủ");
    assertThat(draft.getStatus()).isEqualTo(ContentDraftStatus.REJECTED);
    assertThatThrownBy(() -> draft.approve("editor", REVIEWED_AT, null))
        .isInstanceOf(IllegalStateException.class);
  }

  private ContentDraft readyDraft() {
    Match match = mock(Match.class);
    MatchAnalytics analytics =
        new MatchAnalytics(
            match,
            Provider.SOFASCORE,
            MatchAnalyticsStatus.READY,
            new BigDecimal("1.5"),
            new BigDecimal("1.1"),
            new BigDecimal("0.5"),
            new BigDecimal("0.6"),
            new BigDecimal("0.5"),
            new BigDecimal("0.2"),
            new BigDecimal("0.3"),
            new BigDecimal("0.6"),
            new BigDecimal("0.5"),
            new BigDecimal("70"),
            5,
            5,
            "model-v1",
            null,
            COMPUTED_AT);
    ReflectionTestUtils.setField(analytics, "id", 900L);
    ContentDraft draft =
        new ContentDraft(
            match,
            analytics,
            Provider.SOFASCORE,
            ContentDraftStatus.GENERATED,
            "Home vs Away",
            "Match preview content",
            "model-v1",
            "template-v1");
    Map<String, String> fields =
        Map.of(
            "home_xg",
            "homeExpectedGoals",
            "away_xg",
            "awayExpectedGoals",
            "home_win_probability",
            "homeWinProbability",
            "draw_probability",
            "drawProbability",
            "away_win_probability",
            "awayWinProbability",
            "both_teams_score_probability",
            "bothTeamsScoreProbability",
            "match_attractiveness_index",
            "matchAttractivenessIndex",
            "home_form_index",
            "homeFormIndex",
            "away_form_index",
            "awayFormIndex");
    fields.forEach(
        (key, field) -> draft.addEvidence(key, key, "MATCH_ANALYTICS", 900L, field, "0.5"));
    return draft;
  }
}
