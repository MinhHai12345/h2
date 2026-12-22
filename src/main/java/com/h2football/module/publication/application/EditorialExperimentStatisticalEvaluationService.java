package com.h2football.module.publication.application;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adds uncertainty intervals to the descriptive experiment performance report. The intervals
 * quantify sampling variability only; they do not remove selection bias.
 */
@Service
@Transactional(readOnly = true)
public class EditorialExperimentStatisticalEvaluationService {
  private static final double Z_95 = 1.96;
  private static final double RATE_SCALE = 1000.0;

  private final EditorialExperimentPerformanceService performance;

  public EditorialExperimentStatisticalEvaluationService(
      EditorialExperimentPerformanceService performance) {
    this.performance = performance;
  }

  public StatisticalEvaluation evaluate(Long experimentId) {
    EditorialExperimentPerformanceService.ExperimentPerformanceReport report =
        performance.report(experimentId);

    List<VariantInterval> intervals =
        report.variants().stream().map(variant -> interval(variant)).toList();
    List<PairwiseDifference> differences = new ArrayList<>();
    if (report.comparisonEligible()) {
      for (int left = 0; left < report.variants().size(); left++) {
        for (int right = left + 1; right < report.variants().size(); right++) {
          var first = report.variants().get(left);
          var second = report.variants().get(right);
          if (first.sampleSizeQualified()
              && second.sampleSizeQualified()
              && first.views() > 0
              && second.views() > 0) {
            differences.add(difference(first, second));
          }
        }
      }
    }

    return new StatisticalEvaluation(
        report.experimentId(),
        report.title(),
        report.comparisonEligible(),
        intervals,
        differences,
        "Khoảng tin cậy 95% dùng xấp xỉ Poisson cho số lượt tương tác trên mỗi lượt xem. "
            + "Đây là độ bất định lấy mẫu, không điều chỉnh sai lệch phân nhóm, khác biệt nội dung "
            + "hoặc yếu tố gây nhiễu; không được diễn giải thành bằng chứng nhân quả.");
  }

  private VariantInterval interval(
      EditorialExperimentPerformanceService.VariantPerformance variant) {
    if (variant.views() <= 0 || !variant.sampleSizeQualified()) {
      return new VariantInterval(
          variant.variantKey(),
          variant.observedPublicationCount(),
          variant.views(),
          variant.interactionRatePercent(),
          null,
          null,
          false);
    }
    long interactions =
        Math.addExact(Math.addExact(variant.reactions(), variant.forwards()), variant.comments());
    double exposure = variant.views();
    double ratePerThousand = interactions * RATE_SCALE / exposure;
    double standardError = Math.sqrt(Math.max(interactions, 0.5)) * RATE_SCALE / exposure;
    return new VariantInterval(
        variant.variantKey(),
        variant.observedPublicationCount(),
        variant.views(),
        ratePerThousand,
        Math.max(0.0, ratePerThousand - Z_95 * standardError),
        ratePerThousand + Z_95 * standardError,
        true);
  }

  private PairwiseDifference difference(
      EditorialExperimentPerformanceService.VariantPerformance first,
      EditorialExperimentPerformanceService.VariantPerformance second) {
    long firstInteractions =
        Math.addExact(Math.addExact(first.reactions(), first.forwards()), first.comments());
    long secondInteractions =
        Math.addExact(Math.addExact(second.reactions(), second.forwards()), second.comments());
    double firstRate = firstInteractions * RATE_SCALE / first.views();
    double secondRate = secondInteractions * RATE_SCALE / second.views();
    double standardError =
        RATE_SCALE
            * Math.sqrt(
                Math.max(firstInteractions, 0.5) / Math.pow(first.views(), 2)
                    + Math.max(secondInteractions, 0.5) / Math.pow(second.views(), 2));
    double delta = firstRate - secondRate;
    return new PairwiseDifference(
        first.variantKey(),
        second.variantKey(),
        delta,
        delta - Z_95 * standardError,
        delta + Z_95 * standardError,
        delta - Z_95 * standardError > 0 || delta + Z_95 * standardError < 0);
  }

  public record VariantInterval(
      String variantKey,
      long observedPublicationCount,
      long views,
      double interactionsPerThousandViews,
      Double confidence95Lower,
      Double confidence95Upper,
      boolean intervalAvailable) {}

  public record PairwiseDifference(
      String firstVariantKey,
      String secondVariantKey,
      double rateDifferencePerThousandViews,
      double confidence95Lower,
      double confidence95Upper,
      boolean intervalExcludesZero) {}

  public record StatisticalEvaluation(
      Long experimentId,
      String title,
      boolean comparisonEligible,
      List<VariantInterval> variantIntervals,
      List<PairwiseDifference> pairwiseDifferences,
      String interpretationNote) {
    public StatisticalEvaluation {
      variantIntervals = List.copyOf(variantIntervals);
      pairwiseDifferences = List.copyOf(pairwiseDifferences);
    }
  }
}
