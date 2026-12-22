package com.h2football.module.content.application;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentGenerationRun;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class ContentGenerationService {
  private static final Logger log = LoggerFactory.getLogger(ContentGenerationService.class);
  private final List<ContentGenerationProvider> providers;
  private final ContentGenerationRunRepository runs;
  private final ContentGenerationBudget budget;
  private final ContentGenerationCircuitBreaker breaker;
  private final ContentEvidenceValidator validator;
  private final ContentDraftQualityService quality;
  private final ContentEditorialEvaluationService evaluation;
  private final int tokenCeiling;
  private final BigDecimal inputCostPerThousand;
  private final BigDecimal outputCostPerThousand;

  public ContentGenerationService(
      List<ContentGenerationProvider> providers,
      ContentGenerationRunRepository runs,
      ContentGenerationBudget budget,
      ContentGenerationCircuitBreaker breaker,
      ContentEvidenceValidator validator,
      ContentDraftQualityService quality,
      ContentEditorialEvaluationService evaluation,
      @Value("${app.content.llm.max-tokens:1800}") int tokenCeiling,
      @Value("${app.content.llm.input-cost-usd-per-1k:0}") BigDecimal inputCostPerThousand,
      @Value("${app.content.llm.output-cost-usd-per-1k:0}") BigDecimal outputCostPerThousand) {
    this.providers = providers == null ? List.of() : List.copyOf(providers);
    this.runs = runs;
    this.budget = budget;
    this.breaker = breaker;
    this.validator = validator;
    this.quality = quality;
    this.evaluation = evaluation;
    if (tokenCeiling < 1
        || inputCostPerThousand == null
        || outputCostPerThousand == null
        || inputCostPerThousand.signum() < 0
        || outputCostPerThousand.signum() < 0) {
      throw new IllegalArgumentException("Token ceiling and non-negative LLM prices are required");
    }
    this.tokenCeiling = tokenCeiling;
    this.inputCostPerThousand = inputCostPerThousand;
    this.outputCostPerThousand = outputCostPerThousand;
  }

  public void generate(
      ContentDraft draft,
      ContentGenerationProvider.GenerationRequest request,
      String baselineTitle,
      String baselineBody) {
    if (providers.isEmpty()) return;
    ContentGenerationProvider provider = providers.get(0);
    if (!breaker.allowRequest()) {
      recordSkipped(draft, "CIRCUIT_OPEN");
      return;
    }
    ContentGenerationBudget.Permit permit;
    try {
      permit = budget.acquire(tokenCeiling + estimatePromptTokens(request));
    } catch (RuntimeException budgetException) {
      recordSkipped(draft, "BUDGET_CHECK_UNAVAILABLE");
      log.warn(
          "LLM budget check failed for draftId={}; deterministic content retained",
          draft.getId(),
          budgetException);
      return;
    }
    if (permit == null) {
      recordSkipped(draft, "BUDGET_OR_CONCURRENCY_LIMIT");
      return;
    }
    long started = System.nanoTime();
    try (permit) {
      ContentGenerationProvider.GeneratedContent generated = provider.generate(request);
      ContentEvidenceValidator.ValidationResult validation =
          validator.validate(
              generated.title(), generated.body(), baselineTitle, baselineBody, request.evidence());
      if (!validation.valid()) {
        breaker.recordFailure();
        record(
            draft,
            "REJECTED",
            generated,
            null,
            elapsed(started),
            cost(generated),
            String.join(",", validation.errors()));
        return;
      }
      draft.replaceGeneratedContent(generated.title(), generated.body());
      ContentDraftQualityService.QualityReport qualityReport = quality.evaluate(draft);
      if (!qualityReport.passed()) {
        draft.replaceGeneratedContent(baselineTitle, baselineBody);
        breaker.recordFailure();
        record(
            draft,
            "REJECTED",
            generated,
            null,
            elapsed(started),
            cost(generated),
            "DRAFT_QUALITY_GATE_FAILED");
        return;
      }
      ContentEditorialEvaluationService.Evaluation result =
          evaluation.evaluate(generated.title(), generated.body(), validation);
      if (!result.publishableForReview()) {
        draft.replaceGeneratedContent(baselineTitle, baselineBody);
        breaker.recordFailure();
        record(
            draft,
            "REJECTED",
            generated,
            result.score(),
            elapsed(started),
            cost(generated),
            "EDITORIAL_SCORE_BELOW_THRESHOLD");
        return;
      }
      breaker.recordSuccess();
      record(
          draft, "SUCCEEDED", generated, result.score(), elapsed(started), cost(generated), null);
    } catch (RuntimeException exception) {
      try {
        draft.replaceGeneratedContent(baselineTitle, baselineBody);
      } catch (RuntimeException fallbackException) {
        log.error(
            "Unable to restore deterministic content for draftId={}",
            draft.getId(),
            fallbackException);
      }
      breaker.recordFailure();
      record(
          draft,
          "FAILED",
          null,
          null,
          elapsed(started),
          null,
          exception.getClass().getSimpleName());
      log.warn(
          "LLM generation failed for draftId={}; deterministic content retained",
          draft.getId(),
          exception);
    }
  }

  private void recordSkipped(ContentDraft draft, String failure) {
    try {
      // No provider request was made, so both token counts are known to be exactly zero.
      runs.save(
          new ContentGenerationRun(
              draft, "SKIPPED", null, null, 0, 0, 0, BigDecimal.ZERO, null, failure));
    } catch (RuntimeException persistenceException) {
      log.error(
          "Unable to persist skipped LLM generation history for draftId={}",
          draft.getId(),
          persistenceException);
    }
  }

  private void record(
      ContentDraft draft,
      String status,
      ContentGenerationProvider.GeneratedContent generated,
      Integer score,
      long latency,
      BigDecimal cost,
      String failure) {
    try {
      runs.save(
          new ContentGenerationRun(
              draft,
              status,
              generated == null ? null : generated.provider(),
              generated == null ? null : generated.model(),
              generated == null ? null : generated.promptTokens(),
              generated == null ? null : generated.completionTokens(),
              latency,
              cost,
              score,
              failure));
    } catch (RuntimeException persistenceException) {
      log.error(
          "Unable to persist LLM generation history for draftId={}",
          draft.getId(),
          persistenceException);
    }
  }

  private BigDecimal cost(ContentGenerationProvider.GeneratedContent generated) {
    if (generated.promptTokens() == null
        || generated.completionTokens() == null
        || (inputCostPerThousand.signum() == 0 && outputCostPerThousand.signum() == 0)) {
      return null;
    }
    return inputCostPerThousand
        .multiply(BigDecimal.valueOf(generated.promptTokens()))
        .add(outputCostPerThousand.multiply(BigDecimal.valueOf(generated.completionTokens())))
        .divide(BigDecimal.valueOf(1000), 6, java.math.RoundingMode.HALF_UP);
  }

  private int estimatePromptTokens(ContentGenerationProvider.GenerationRequest request) {
    int characters =
        request.baselineBody().length()
            + request.baselineTitle().length()
            + request.matchContext().length()
            + request.evidence().stream()
                .mapToInt(
                    item ->
                        item.key().length()
                            + item.label().length()
                            + item.value().length()
                            + item.sourceField().length())
                .sum();
    return Math.max(1, (characters + 3) / 4);
  }

  private long elapsed(long started) {
    return Math.max(0, (System.nanoTime() - started) / 1_000_000);
  }
}
