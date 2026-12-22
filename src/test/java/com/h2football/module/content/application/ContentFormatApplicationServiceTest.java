package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.application.ContentFormatApplicationService.ContentFormat;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContentFormatApplicationServiceTest {
  private ContentDraftApplicationService drafts;
  private ContentDraftQualityService quality;
  private ContentFormatApplicationService service;
  private ContentDraft draft;

  @BeforeEach
  void setUp() {
    drafts = mock(ContentDraftApplicationService.class);
    quality = mock(ContentDraftQualityService.class);
    service = new ContentFormatApplicationService(drafts, quality);
    draft = mock(ContentDraft.class);
    when(drafts.get(42L)).thenReturn(draft);
    when(draft.getStatus()).thenReturn(ContentDraftStatus.GENERATED);
    when(draft.getTitle()).thenReturn("Arsenal vs Chelsea | Nhận định trước trận");
    when(draft.getBody())
        .thenReturn(
            "📊 PHÂN TÍCH TRƯỚC TRẬN\n\nPremier League\nArsenal vs Chelsea\n"
                + "xG dự kiến: 1.65 - 1.10\nNguồn dữ liệu: SOFASCORE");
    ContentDraftEvidence homeXgEvidence = evidence("xG đội chủ nhà", "1.65");
    when(draft.getEvidence()).thenReturn(List.of(homeXgEvidence));
    when(quality.evaluate(draft))
        .thenReturn(new ContentDraftQualityService.QualityReport(true, List.of(), List.of()));
  }

  @Test
  void createsPlatformVariantsWithoutChangingSourceClaims() {
    var variants = service.generate(42L);

    assertThat(variants).hasSize(5);
    assertThat(variants)
        .extracting(ContentFormatApplicationService.ContentFormatVariant::format)
        .containsExactly(
            ContentFormat.FACEBOOK_POST,
            ContentFormat.TELEGRAM_BRIEF,
            ContentFormat.SHORT_VIDEO_SCRIPT,
            ContentFormat.INSTAGRAM_CAROUSEL,
            ContentFormat.INFOGRAPHIC_BRIEF);
    assertThat(variants.get(0).body()).contains("xG dự kiến: 1.65 - 1.10");
    assertThat(variants.get(2).segments()).hasSize(3);
    assertThat(variants.get(3).segments()).anyMatch(value -> value.contains("Premier League"));
    assertThat(variants.get(4).body()).contains("xG đội chủ nhà: 1.65");
  }

  @Test
  void blocksDraftsThatFailQualityValidation() {
    when(quality.evaluate(draft))
        .thenReturn(
            new ContentDraftQualityService.QualityReport(
                false, List.of("EVIDENCE_MISSING:home_xg"), List.of()));

    assertThatThrownBy(() -> service.generate(42L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("EVIDENCE_MISSING:home_xg");
  }

  @Test
  void rejectsBlockedDraftsBeforeFormatting() {
    when(draft.getStatus()).thenReturn(ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA);

    assertThatThrownBy(() -> service.generate(42L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("not eligible");
  }

  private ContentDraftEvidence evidence(String label, String value) {
    ContentDraftEvidence evidence = mock(ContentDraftEvidence.class);
    when(evidence.getClaimLabel()).thenReturn(label);
    when(evidence.getSourceValue()).thenReturn(value);
    return evidence;
  }
}
