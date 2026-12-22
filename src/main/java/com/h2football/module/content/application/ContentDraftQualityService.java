package com.h2football.module.content.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class ContentDraftQualityService {
  private static final Map<String, Claim> CLAIMS = claims();

  public QualityReport evaluate(ContentDraft draft) {
    if (draft == null) throw new IllegalArgumentException("draft is required");
    List<String> blockers = new ArrayList<>();
    List<String> warnings = new ArrayList<>();
    MatchAnalytics analytics = draft.getAnalytics();
    if (draft.getTitle() == null || draft.getTitle().isBlank()) blockers.add("TITLE_EMPTY");
    if (draft.getBody() == null || draft.getBody().isBlank()) blockers.add("BODY_EMPTY");
    if (analytics == null || analytics.getStatus() != MatchAnalyticsStatus.READY) {
      blockers.add("ANALYTICS_NOT_READY");
    } else if (draft.getAnalyticsComputedAt() == null
        || !draft.getAnalyticsComputedAt().equals(analytics.getComputedAt())) {
      blockers.add("ANALYTICS_SNAPSHOT_STALE");
    }

    Map<String, ContentDraftEvidence> evidenceByKey = new LinkedHashMap<>();
    for (ContentDraftEvidence evidence : draft.getEvidence()) {
      if (evidenceByKey.putIfAbsent(evidence.getClaimKey(), evidence) != null)
        blockers.add("EVIDENCE_DUPLICATE");
    }
    for (Map.Entry<String, Claim> entry : CLAIMS.entrySet()) {
      String key = entry.getKey();
      Claim claim = entry.getValue();
      ContentDraftEvidence evidence = evidenceByKey.get(key);
      if (evidence == null) {
        blockers.add("EVIDENCE_MISSING:" + key);
        continue;
      }
      if (!"MATCH_ANALYTICS".equals(evidence.getSourceType())
          || analytics == null
          || analytics.getId() == null
          || !analytics.getId().equals(evidence.getSourceRecordId())
          || !claim.field().equals(evidence.getSourceField())
          || evidence.getSourceValue() == null
          || evidence.getSourceValue().isBlank()) {
        blockers.add("EVIDENCE_INVALID:" + key);
        continue;
      }
      try {
        String rendered = claim.render(new BigDecimal(evidence.getSourceValue()));
        if (draft.getBody() == null || !draft.getBody().contains(rendered))
          blockers.add("CLAIM_NOT_BACKED:" + key);
      } catch (NumberFormatException exception) {
        blockers.add("EVIDENCE_NOT_NUMERIC:" + key);
      }
    }
    if (evidenceByKey.size() > CLAIMS.size()) warnings.add("UNRECOGNIZED_EVIDENCE_PRESENT");
    return new QualityReport(blockers.isEmpty(), List.copyOf(blockers), List.copyOf(warnings));
  }

  public String renderEvidenceValue(ContentDraftEvidence evidence) {
    if (evidence == null || evidence.getSourceValue() == null) {
      throw new IllegalArgumentException("Evidence with a numeric source value is required");
    }
    Claim claim = CLAIMS.get(evidence.getClaimKey());
    if (claim == null) {
      return evidence.getSourceValue();
    }
    return claim.render(new BigDecimal(evidence.getSourceValue()));
  }

  private static Map<String, Claim> claims() {
    Map<String, Claim> claims = new LinkedHashMap<>();
    claims.put("home_xg", new Claim("homeExpectedGoals", false, 2));
    claims.put("away_xg", new Claim("awayExpectedGoals", false, 2));
    claims.put("home_win_probability", new Claim("homeWinProbability", true, 1));
    claims.put("draw_probability", new Claim("drawProbability", true, 1));
    claims.put("away_win_probability", new Claim("awayWinProbability", true, 1));
    claims.put("both_teams_score_probability", new Claim("bothTeamsScoreProbability", true, 1));
    claims.put("match_attractiveness_index", new Claim("matchAttractivenessIndex", false, 2));
    claims.put("home_form_index", new Claim("homeFormIndex", false, 2));
    claims.put("away_form_index", new Claim("awayFormIndex", false, 2));
    claims.put("home_history_matches", new Claim("homeHistoryMatches", false, 0));
    claims.put("away_history_matches", new Claim("awayHistoryMatches", false, 0));
    return Map.copyOf(claims);
  }

  private record Claim(String field, boolean percentage, int scale) {
    String render(BigDecimal value) {
      BigDecimal renderedValue = percentage ? value.multiply(BigDecimal.valueOf(100)) : value;
      return renderedValue.setScale(percentage ? 1 : scale, RoundingMode.HALF_UP).toPlainString();
    }
  }

  public record QualityReport(boolean passed, List<String> blockers, List<String> warnings) {}
}
