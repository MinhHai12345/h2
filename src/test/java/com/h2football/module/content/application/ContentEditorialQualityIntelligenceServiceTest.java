package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContentEditorialQualityIntelligenceServiceTest {
  private final ContentDraftApplicationService drafts = mock(ContentDraftApplicationService.class);
  private final ContentDraftQualityService factualQuality = mock(ContentDraftQualityService.class);
  private final ContentEditorialEvaluationService editorial =
      new ContentEditorialEvaluationService();
  private final ContentEditorialQualityIntelligenceService service =
      new ContentEditorialQualityIntelligenceService(drafts, factualQuality, editorial);

  @Test
  void returnsDimensionScoresAndKeepsFactualGateAsMandatoryRequirement() {
    ContentDraft draft = mock(ContentDraft.class);
    when(drafts.get(42L)).thenReturn(draft);
    when(draft.getTitle()).thenReturn("Phân tích dữ liệu trận đấu");
    when(draft.getBody()).thenReturn("Nội dung ngắn.");
    when(draft.getRevision()).thenReturn(3);
    when(factualQuality.evaluate(draft))
        .thenReturn(
            new ContentDraftQualityService.QualityReport(
                false,
                List.of("EVIDENCE_MISSING:home_xg"),
                List.of("UNRECOGNIZED_EVIDENCE_PRESENT")));

    var report = service.evaluate(42L);

    assertThat(report.draftId()).isEqualTo(42L);
    assertThat(report.revision()).isEqualTo(3);
    assertThat(report.factualGatePassed()).isFalse();
    assertThat(report.publishableForReview()).isFalse();
    assertThat(report.factualBlockers()).containsExactly("EVIDENCE_MISSING:home_xg");
    assertThat(report.dimensions()).hasSize(5);
    assertThat(report.recommendations()).isNotEmpty();
  }
}
