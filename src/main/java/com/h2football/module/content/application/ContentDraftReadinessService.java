package com.h2football.module.content.application;

import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentDraftReadinessService {
  private final ContentDraftQualityService quality;

  public ContentDraftReadinessService(ContentDraftQualityService quality) {
    this.quality = quality;
  }

  public ReadinessResult evaluate(ContentDraft draft) {
    if (draft == null) throw new IllegalArgumentException("draft is required");
    List<String> blockers = new ArrayList<>();
    if (draft.getStatus() != ContentDraftStatus.APPROVED) blockers.add("DRAFT_NOT_APPROVED");
    if (draft.getAnalytics().getStatus() != MatchAnalyticsStatus.READY)
      blockers.add("ANALYTICS_NOT_READY");
    if (draft.getTitle() == null || draft.getTitle().isBlank()) blockers.add("TITLE_EMPTY");
    if (draft.getBody() == null || draft.getBody().isBlank()) blockers.add("BODY_EMPTY");
    ContentDraftQualityService.QualityReport report = quality.evaluate(draft);
    blockers.addAll(report.blockers());
    return new ReadinessResult(blockers.isEmpty(), List.copyOf(blockers), report.warnings());
  }

  public record ReadinessResult(boolean ready, List<String> blockers, List<String> warnings) {}
}
