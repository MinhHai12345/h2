package com.h2football.module.publication.application;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationBreakdown;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LlmCostIntelligenceService {
  private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);
  private static final BigDecimal THIRTY_DAYS_IN_SECONDS = BigDecimal.valueOf(30L * 86400L);
  private final ContentGenerationRunRepository runs;
  private final ContentGenerationMonitoringService monitoring;
  private final BigDecimal monthlyBudgetUsd;

  public LlmCostIntelligenceService(
      ContentGenerationRunRepository runs,
      ContentGenerationMonitoringService monitoring,
      @Value("${app.content.llm.monthly-budget-usd:0}") BigDecimal monthlyBudgetUsd) {
    if (monthlyBudgetUsd == null || monthlyBudgetUsd.signum() < 0) {
      throw new IllegalArgumentException("monthlyBudgetUsd cannot be negative");
    }
    this.runs = runs;
    this.monitoring = monitoring;
    this.monthlyBudgetUsd = monthlyBudgetUsd;
  }

  public CostReport report(Instant from, Instant to) {
    ContentGenerationMonitoringService.MonitoringReport base = monitoring.report(from, to);
    Instant start = base.from();
    Instant end = base.to();
    List<GenerationBreakdown> rows = runs.aggregateGenerationBreakdown(start, end);

    long totalRuns = 0;
    long coveredRuns = 0;
    long promptTokens = 0;
    long completionTokens = 0;
    long promptTokenCoverageRuns = 0;
    long completionTokenCoverageRuns = 0;
    BigDecimal observedCost = BigDecimal.ZERO;
    Map<String, MutableProviderCost> providers = new LinkedHashMap<>();

    for (GenerationBreakdown row : rows) {
      totalRuns = Math.addExact(totalRuns, row.getRunCount());
      promptTokens = Math.addExact(promptTokens, value(row.getPromptTokens()));
      completionTokens = Math.addExact(completionTokens, value(row.getCompletionTokens()));
      promptTokenCoverageRuns =
          Math.addExact(promptTokenCoverageRuns, row.getPromptTokenSampleCount());
      completionTokenCoverageRuns =
          Math.addExact(completionTokenCoverageRuns, row.getCompletionTokenSampleCount());
      coveredRuns = Math.addExact(coveredRuns, row.getCostSampleCount());
      if (row.getEstimatedCostUsd() != null)
        observedCost = observedCost.add(row.getEstimatedCostUsd());
      String key = row.getProvider() + "\u0000" + row.getModel();
      providers
          .computeIfAbsent(
              key, ignored -> new MutableProviderCost(row.getProvider(), row.getModel()))
          .add(row);
    }

    long tokens = Math.addExact(promptTokens, completionTokens);
    boolean complete = totalRuns > 0 && coveredRuns == totalRuns;
    BigDecimal completeCost = complete ? scale(observedCost) : null;
    boolean tokenUsageComplete =
        totalRuns > 0
            && promptTokenCoverageRuns == totalRuns
            && completionTokenCoverageRuns == totalRuns;
    BigDecimal costPerThousandTokens =
        complete && tokenUsageComplete && tokens > 0
            ? observedCost
                .multiply(THOUSAND)
                .divide(BigDecimal.valueOf(tokens), 6, RoundingMode.HALF_UP)
            : null;
    Duration window = Duration.between(start, end);
    BigDecimal windowSeconds =
        BigDecimal.valueOf(window.getSeconds()).add(BigDecimal.valueOf(window.getNano(), 9));
    BigDecimal monthlyProjection =
        complete && windowSeconds.signum() > 0
            ? observedCost
                .multiply(THIRTY_DAYS_IN_SECONDS)
                .divide(windowSeconds, 6, RoundingMode.HALF_UP)
            : null;

    List<CostInsight> insights = new ArrayList<>();
    if (totalRuns > 0 && coveredRuns < totalRuns) {
      insights.add(
          new CostInsight(
              "COST_TELEMETRY_INCOMPLETE",
              "WARNING",
              "Một phần lượt sinh chưa có dữ liệu chi phí.",
              "Kiểm tra usage metadata từ provider và cấu hình đơn giá đầu vào/đầu ra."));
    }
    if (totalRuns > 0
        && (promptTokenCoverageRuns < totalRuns || completionTokenCoverageRuns < totalRuns)) {
      insights.add(
          new CostInsight(
              "TOKEN_TELEMETRY_INCOMPLETE",
              "WARNING",
              "Usage token chưa được ghi nhận đầy đủ cho mọi lượt sinh.",
              "Kiểm tra provider usage metadata; không diễn giải token thiếu thành giá trị 0."));
    }
    if (monthlyBudgetUsd.signum() > 0
        && monthlyProjection != null
        && monthlyProjection.compareTo(monthlyBudgetUsd) > 0) {
      insights.add(
          new CostInsight(
              "MONTHLY_COST_BUDGET_AT_RISK",
              "CRITICAL",
              "Chi phí tháng dự phóng vượt ngân sách cấu hình.",
              "Rà soát giới hạn token, lựa chọn mô hình và phân bổ khối lượng xử lý."));
    }
    if (totalRuns == 0) {
      insights.add(
          new CostInsight(
              "NO_COST_DATA",
              "INFO",
              "Không có lượt sinh trong khoảng thời gian đã chọn.",
              "Tiếp tục thu thập dữ liệu trước khi đánh giá chi phí."));
    }

    return new CostReport(
        start,
        end,
        totalRuns,
        coveredRuns,
        percentage(coveredRuns, totalRuns),
        promptTokens,
        completionTokens,
        promptTokenCoverageRuns,
        percentage(promptTokenCoverageRuns, totalRuns),
        completionTokenCoverageRuns,
        percentage(completionTokenCoverageRuns, totalRuns),
        scale(observedCost),
        completeCost,
        complete,
        costPerThousandTokens,
        monthlyProjection,
        monthlyBudgetUsd.signum() == 0 ? null : scale(monthlyBudgetUsd),
        List.copyOf(insights),
        providers.values().stream().map(MutableProviderCost::toResult).toList());
  }

  private static long value(Long value) {
    return value == null ? 0 : value;
  }

  private static BigDecimal scale(BigDecimal value) {
    return value.setScale(6, RoundingMode.HALF_UP);
  }

  private static double percentage(long numerator, long denominator) {
    return denominator == 0
        ? 0.0
        : BigDecimal.valueOf(numerator)
            .multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP)
            .doubleValue();
  }

  private static final class MutableProviderCost {
    private final String provider;
    private final String model;
    private long runs;
    private long covered;
    private long promptCoverage;
    private long completionCoverage;
    private long tokens;
    private BigDecimal cost = BigDecimal.ZERO;

    private MutableProviderCost(String provider, String model) {
      this.provider = provider;
      this.model = model;
    }

    private void add(GenerationBreakdown row) {
      runs = Math.addExact(runs, row.getRunCount());
      covered = Math.addExact(covered, row.getCostSampleCount());
      promptCoverage = Math.addExact(promptCoverage, row.getPromptTokenSampleCount());
      completionCoverage = Math.addExact(completionCoverage, row.getCompletionTokenSampleCount());
      tokens =
          Math.addExact(
              tokens,
              Math.addExact(value(row.getPromptTokens()), value(row.getCompletionTokens())));
      if (row.getEstimatedCostUsd() != null) cost = cost.add(row.getEstimatedCostUsd());
    }

    private ProviderCost toResult() {
      boolean complete = runs > 0 && covered == runs;
      return new ProviderCost(
          provider,
          model,
          runs,
          covered,
          percentage(covered, runs),
          promptCoverage,
          percentage(promptCoverage, runs),
          completionCoverage,
          percentage(completionCoverage, runs),
          tokens,
          complete ? scale(cost) : null,
          complete);
    }
  }

  public record CostInsight(String code, String severity, String message, String recommendation) {}

  public record ProviderCost(
      String provider,
      String model,
      long totalRuns,
      long costCoveredRuns,
      double costCoveragePercent,
      long promptTokenCoverageRuns,
      double promptTokenCoveragePercent,
      long completionTokenCoverageRuns,
      double completionTokenCoveragePercent,
      long totalTokens,
      BigDecimal completeCostUsd,
      boolean costDataComplete) {}

  public record CostReport(
      Instant from,
      Instant to,
      long totalRuns,
      long costCoveredRuns,
      double costCoveragePercent,
      long promptTokens,
      long completionTokens,
      long promptTokenCoverageRuns,
      double promptTokenCoveragePercent,
      long completionTokenCoverageRuns,
      double completionTokenCoveragePercent,
      BigDecimal observedCostUsd,
      BigDecimal completeCostUsd,
      boolean costDataComplete,
      BigDecimal costPerThousandTokensUsd,
      BigDecimal projectedMonthlyCostUsd,
      BigDecimal monthlyBudgetUsd,
      List<CostInsight> insights,
      List<ProviderCost> providers) {
    public CostReport {
      insights = List.copyOf(insights);
      providers = List.copyOf(providers);
    }
  }
}
