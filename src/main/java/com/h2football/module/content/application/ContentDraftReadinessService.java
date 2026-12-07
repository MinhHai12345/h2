package com.h2football.module.content.application;

import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentDraftReadinessService {
  private static final Set<String> REQUIRED_CLAIMS = Set.of(
      "home_xg", "away_xg", "home_win_probability", "draw_probability",
      "away_win_probability", "both_teams_score_probability", "match_attractiveness_index",
      "home_form_index", "away_form_index");

  public ReadinessResult evaluate(ContentDraft draft) {
    if (draft == null) throw new IllegalArgumentException("draft is required");
    List<String> blockers = new ArrayList<>();
    if (draft.getStatus() != ContentDraftStatus.APPROVED) blockers.add("DRAFT_NOT_APPROVED");
    if (draft.getAnalytics().getStatus() != MatchAnalyticsStatus.READY) blockers.add("ANALYTICS_NOT_READY");
    if (draft.getTitle() == null || draft.getTitle().isBlank()) blockers.add("TITLE_EMPTY");
    if (draft.getBody() == null || draft.getBody().isBlank()) blockers.add("BODY_EMPTY");
    Set<String> presentClaims = draft.getEvidence().stream().map(ContentDraftEvidence::getClaimKey).collect(Collectors.toSet());
    if (!presentClaims.containsAll(REQUIRED_CLAIMS)) blockers.add("EVIDENCE_INCOMPLETE");
    for (ContentDraftEvidence evidence : draft.getEvidence()) {
      if (!"MATCH_ANALYTICS".equals(evidence.getSourceType())
          || draft.getAnalytics().getId() == null
          || !draft.getAnalytics().getId().equals(evidence.getSourceRecordId())
          || evidence.getSourceField() == null || evidence.getSourceField().isBlank()
          || evidence.getSourceValue() == null || evidence.getSourceValue().isBlank()) {
        blockers.add("EVIDENCE_INVALID");
        break;
      }
    }
    return new ReadinessResult(blockers.isEmpty(), List.copyOf(blockers));
  }

  public record ReadinessResult(boolean ready, List<String> blockers) {}
}
