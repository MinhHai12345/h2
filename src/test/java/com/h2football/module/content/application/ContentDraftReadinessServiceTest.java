package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.match.domain.model.Match;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ContentDraftReadinessServiceTest {
  private final ContentDraftReadinessService service =
      new ContentDraftReadinessService(new ContentDraftQualityService());

  @Test
  void blocksDraftUntilApprovedAndEvidenceComplete() {
    Match match = mock(Match.class);
    MatchAnalytics analytics =
        new MatchAnalytics(
            match,
            Provider.SOFASCORE,
            MatchAnalyticsStatus.READY,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            0,
            0,
            "model-v1",
            null,
            Instant.parse("2026-12-07T09:00:00Z"));
    ReflectionTestUtils.setField(analytics, "id", 902L);
    ContentDraft draft =
        new ContentDraft(
            match,
            analytics,
            Provider.SOFASCORE,
            ContentDraftStatus.GENERATED,
            "Home vs Away",
            "Preview",
            "model-v1",
            "template-v1");

    var result = service.evaluate(draft);

    assertThat(result.ready()).isFalse();
    assertThat(result.blockers()).contains("DRAFT_NOT_APPROVED", "EVIDENCE_MISSING:home_xg");
  }
}
