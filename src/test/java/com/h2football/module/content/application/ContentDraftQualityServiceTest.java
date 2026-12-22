package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ContentDraftQualityServiceTest {
  private final ContentDraftQualityService service = new ContentDraftQualityService();

  @Test
  void passesWhenEveryStatisticalClaimHasMatchingEvidence() {
    ContentDraft draft = draft();
    add(draft, "home_xg", "homeExpectedGoals", "1.65");
    add(draft, "away_xg", "awayExpectedGoals", "1.10");
    add(draft, "home_win_probability", "homeWinProbability", "0.72");
    add(draft, "draw_probability", "drawProbability", "0.55");
    add(draft, "away_win_probability", "awayWinProbability", "0.48");
    add(draft, "both_teams_score_probability", "bothTeamsScoreProbability", "0.25");
    add(draft, "match_attractiveness_index", "matchAttractivenessIndex", "76.2");
    add(draft, "home_form_index", "homeFormIndex", "0.62");
    add(draft, "away_form_index", "awayFormIndex", "0.58");
    add(draft, "home_history_matches", "homeHistoryMatches", "5");
    add(draft, "away_history_matches", "awayHistoryMatches", "5");
    var report = service.evaluate(draft);
    assertThat(report.passed()).isTrue();
    assertThat(report.blockers()).isEmpty();
  }

  @Test
  void blocksMissingEvidenceAndNumericalClaimsThatDoNotMatchEvidence() {
    ContentDraft draft = draft();
    add(draft, "home_xg", "homeExpectedGoals", "1.20");
    var report = service.evaluate(draft);
    assertThat(report.passed()).isFalse();
    assertThat(report.blockers()).contains("CLAIM_NOT_BACKED:home_xg", "EVIDENCE_MISSING:away_xg");
  }

  @Test
  void blocksDraftWhenAnalyticsSnapshotHasBeenRebuilt() {
    ContentDraft draft = draft();
    ReflectionTestUtils.setField(
        draft.getAnalytics(), "computedAt", Instant.parse("2026-12-07T11:00:00Z"));
    assertThat(service.evaluate(draft).blockers()).contains("ANALYTICS_SNAPSHOT_STALE");
  }

  private ContentDraft draft() {
    Match match = mock(Match.class);
    MatchAnalytics analytics =
        new MatchAnalytics(
            match,
            Provider.SOFASCORE,
            MatchAnalyticsStatus.READY,
            new BigDecimal("1.65"),
            new BigDecimal("1.10"),
            new BigDecimal("0.62"),
            new BigDecimal("0.58"),
            new BigDecimal("0.72"),
            new BigDecimal("0.55"),
            new BigDecimal("0.48"),
            new BigDecimal("0.4"),
            new BigDecimal("0.25"),
            new BigDecimal("76.2"),
            5,
            5,
            "model-v1",
            null,
            Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(analytics, "id", 901L);
    return new ContentDraft(
        match,
        analytics,
        Provider.SOFASCORE,
        ContentDraftStatus.GENERATED,
        "Home vs Away",
        "1.65 - 1.10 | 72.0% | 55.0% | 48.0% | 25.0% | 76.20/100 | 0.62 | 0.58 | 5 / 5",
        "model-v1",
        "template-v1");
  }

  private void add(ContentDraft draft, String key, String field, String value) {
    draft.addEvidence(key, key, "MATCH_ANALYTICS", 901L, field, value);
  }
}
