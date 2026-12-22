package com.h2football.module.content.application;

import com.h2football.module.content.domain.model.ContentDraft;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentEditorialQualityIntelligenceService {
  private final ContentDraftApplicationService drafts;
  private final ContentDraftQualityService draftQuality;
  private final ContentEditorialEvaluationService editorialEvaluation;

  public ContentEditorialQualityIntelligenceService(
      ContentDraftApplicationService drafts,
      ContentDraftQualityService draftQuality,
      ContentEditorialEvaluationService editorialEvaluation) {
    this.drafts = drafts;
    this.draftQuality = draftQuality;
    this.editorialEvaluation = editorialEvaluation;
  }

  public QualityIntelligenceReport evaluate(Long draftId) {
    if (draftId == null || draftId <= 0) {
      throw new IllegalArgumentException("A positive draftId is required");
    }
    ContentDraft draft = drafts.get(draftId);
    ContentDraftQualityService.QualityReport factualGate = draftQuality.evaluate(draft);
    ContentEvidenceValidator.ValidationResult validation =
        new ContentEvidenceValidator.ValidationResult(factualGate.passed(), factualGate.blockers());
    ContentEditorialEvaluationService.DetailedEvaluation evaluation =
        editorialEvaluation.evaluateDetailed(draft.getTitle(), draft.getBody(), validation);
    boolean publishableForReview = factualGate.passed() && evaluation.publishableForReview();

    return new QualityIntelligenceReport(
        draftId,
        draft.getRevision(),
        evaluation.score(),
        publishableForReview,
        factualGate.passed(),
        factualGate.blockers(),
        factualGate.warnings(),
        evaluation.dimensions(),
        evaluation.recommendations());
  }

  public record QualityIntelligenceReport(
      Long draftId,
      int revision,
      int score,
      boolean publishableForReview,
      boolean factualGatePassed,
      List<String> factualBlockers,
      List<String> factualWarnings,
      List<ContentEditorialEvaluationService.DimensionScore> dimensions,
      List<String> recommendations) {
    public QualityIntelligenceReport {
      factualBlockers = List.copyOf(factualBlockers);
      factualWarnings = List.copyOf(factualWarnings);
      dimensions = List.copyOf(dimensions);
      recommendations = List.copyOf(recommendations);
    }
  }
}
