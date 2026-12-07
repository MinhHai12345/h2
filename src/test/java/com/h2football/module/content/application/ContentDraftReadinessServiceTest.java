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

class ContentDraftReadinessServiceTest {
  private final ContentDraftReadinessService service = new ContentDraftReadinessService();

  @Test
  void blocksDraftUntilApprovedAndEvidenceComplete() {
    ContentDraft draft = draft();
    var result = service.evaluate(draft);
    assertThat(result.ready()).isFalse();
    assertThat(result.blockers()).contains("DRAFT_NOT_APPROVED", "EVIDENCE_INCOMPLETE");
  }

  @Test
  void approvesOnlyWhenEveryRequiredClaimHasValidEvidence() {
    Match match = mock(Match.class);
    MatchAnalytics analytics = new MatchAnalytics(match, Provider.SOFASCORE,
        MatchAnalyticsStatus.READY, new BigDecimal("1.4"), new BigDecimal("1.0"),
        new BigDecimal("0.5"), new BigDecimal("0.6"), new BigDecimal("0.5"),
        new BigDecimal("0.2"), new BigDecimal("0.3"), new BigDecimal("0.6"),
        new BigDecimal("0.5"), new BigDecimal("70"), 5, 5, "model-v1", null,
        Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(analytics, "id", 901L);
    ContentDraft draft = new ContentDraft(match, analytics, Provider.SOFASCORE,
        ContentDraftStatus.GENERATED, "Home vs Away", "Preview", "model-v1", "template-v1");
    String[][] evidence = {
      {"home_xg","homeExpectedGoals"}, {"away_xg","awayExpectedGoals"},
      {"home_win_probability","homeWinProbability"}, {"draw_probability","drawProbability"},
      {"away_win_probability","awayWinProbability"}, {"both_teams_score_probability","bothTeamsScoreProbability"},
      {"match_attractiveness_index","matchAttractivenessIndex"}, {"home_form_index","homeFormIndex"},
      {"away_form_index","awayFormIndex"}
    };
    for (String[] item : evidence) draft.addEvidence(item[0], item[0], "MATCH_ANALYTICS", 901L, item[1], "0.5");
    draft.submitForReview();
    draft.approve("editor", Instant.parse("2026-12-07T10:00:00Z"), null);

    var result = service.evaluate(draft);
    assertThat(result.ready()).isTrue();
    assertThat(result.blockers()).isEmpty();
  }

  private ContentDraft draft() {
    Match match = mock(Match.class);
    MatchAnalytics analytics = new MatchAnalytics(match, Provider.SOFASCORE,
        MatchAnalyticsStatus.READY, null, null, null, null, null, null, null,
        null, null, null, 0, 0, "model-v1", null, Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(analytics, "id", 902L);
    return new ContentDraft(match, analytics, Provider.SOFASCORE,
        ContentDraftStatus.GENERATED, "Home vs Away", "Preview", "model-v1", "template-v1");
  }
}
