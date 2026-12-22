package com.h2football.module.content.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContentGenerationServiceTest {
  private ContentGenerationRunRepository runs;
  private ContentGenerationBudget budget;
  private ContentGenerationCircuitBreaker breaker;
  private ContentEvidenceValidator validator;
  private ContentDraftQualityService quality;
  private ContentEditorialEvaluationService evaluation;
  private ContentDraft draft;
  private ContentGenerationProvider.GenerationRequest request;

  @BeforeEach
  void setUp() {
    runs = mock(ContentGenerationRunRepository.class);
    when(runs.sumSuccessfulTokensSince(any())).thenReturn(0L);
    budget = new ContentGenerationBudget(runs, 10000, 1);
    breaker = mock(ContentGenerationCircuitBreaker.class);
    when(breaker.allowRequest()).thenReturn(true);
    validator = mock(ContentEvidenceValidator.class);
    when(validator.validate(any(), any(), any(), any(), any()))
        .thenReturn(new ContentEvidenceValidator.ValidationResult(true, List.of()));
    quality = mock(ContentDraftQualityService.class);
    when(quality.evaluate(any()))
        .thenReturn(new ContentDraftQualityService.QualityReport(true, List.of(), List.of()));
    evaluation = mock(ContentEditorialEvaluationService.class);
    when(evaluation.evaluate(any(), any(), any()))
        .thenReturn(new ContentEditorialEvaluationService.Evaluation(92, true, List.of()));
    draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(42L);
    request =
        new ContentGenerationProvider.GenerationRequest(
            "vi",
            "MATCH_PREVIEW",
            "Home FC vs Away FC",
            "Baseline",
            "Baseline body",
            List.of(
                new ContentGenerationProvider.EvidenceItem(
                    "home_xg", "Home xG", "1.65", "homeExpectedGoals")));
  }

  @Test
  void persistsSuccessfulRunAndKeepsGeneratedEditorialCopy() {
    ContentGenerationProvider provider =
        ignored ->
            new ContentGenerationProvider.GeneratedContent(
                "Phân tích dữ liệu Home FC vs Away FC",
                "Đây là nội dung biên tập đủ dài với số liệu xG 1.65 và bối cảnh thống kê được xác minh.",
                "test-provider",
                "test-model",
                100,
                50);
    service(provider).generate(draft, request, "Baseline", "Baseline body");

    verify(draft)
        .replaceGeneratedContent(
            "Phân tích dữ liệu Home FC vs Away FC",
            "Đây là nội dung biên tập đủ dài với số liệu xG 1.65 và bối cảnh thống kê được xác minh.");
    verify(runs)
        .save(
            argThat(
                run ->
                    "SUCCEEDED".equals(run.getStatus())
                        && run.getPromptTokens() == 100
                        && run.getCompletionTokens() == 50
                        && run.getQualityScore() == 92
                        && run.getEstimatedCostUsd() == null));
  }

  @Test
  void fallsBackAndPersistsFailureWhenProviderThrows() {
    ContentGenerationProvider provider =
        ignored -> {
          throw new IllegalStateException("remote failure");
        };
    service(provider).generate(draft, request, "Baseline title", "Baseline body");

    verify(draft).replaceGeneratedContent("Baseline title", "Baseline body");
    verify(runs)
        .save(
            argThat(
                run ->
                    "FAILED".equals(run.getStatus())
                        && "IllegalStateException".equals(run.getFailureCode())));
    verify(breaker).recordFailure();
  }

  @Test
  void recordsSkippedRequestsWithKnownZeroTokenUsage() {
    when(breaker.allowRequest()).thenReturn(false);
    service(
            ignored -> {
              throw new AssertionError("Provider must not be called when the circuit is open");
            })
        .generate(draft, request, "Baseline title", "Baseline body");

    verify(runs)
        .save(
            argThat(
                run ->
                    "SKIPPED".equals(run.getStatus())
                        && run.getPromptTokens() == 0
                        && run.getCompletionTokens() == 0
                        && BigDecimal.ZERO.compareTo(run.getEstimatedCostUsd()) == 0
                        && "CIRCUIT_OPEN".equals(run.getFailureCode())));
  }

  private ContentGenerationService service(ContentGenerationProvider provider) {
    return new ContentGenerationService(
        List.of(provider),
        runs,
        budget,
        breaker,
        validator,
        quality,
        evaluation,
        1800,
        BigDecimal.ZERO,
        BigDecimal.ZERO);
  }
}
