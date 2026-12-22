package com.h2football.module.publication.application;

import com.h2football.module.content.domain.repository.ContentGenerationRunRepository;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationBreakdown;
import com.h2football.module.content.domain.repository.ContentGenerationRunRepository.GenerationDailyAggregate;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository.GeneratedContentPerformanceAggregate;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentGenerationMonitoringService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(30);
  private static final Duration MAX_WINDOW = Duration.ofDays(93);
  private final ContentGenerationRunRepository runs;
  private final PublicationPerformanceSnapshotRepository publicationSnapshots;
  private final Clock clock;

  public ContentGenerationMonitoringService(
      ContentGenerationRunRepository runs,
      PublicationPerformanceSnapshotRepository publicationSnapshots,
      Clock clock) {
    this.runs = runs;
    this.publicationSnapshots = publicationSnapshots;
    this.clock = clock;
  }

  public MonitoringReport report(Instant from, Instant to) {
    Instant now = Instant.now(clock);
    Instant end = to == null ? now : to;
    Instant start = from == null ? end.minus(DEFAULT_WINDOW) : from;
    if (start == null || end == null || !start.isBefore(end) || end.isAfter(now)) {
      throw new IllegalArgumentException(
          "Monitoring range must be valid and cannot be in the future");
    }
    if (Duration.between(start, end).compareTo(MAX_WINDOW) > 0) {
      throw new IllegalArgumentException("Monitoring range must not exceed 93 days");
    }

    List<GenerationBreakdown> breakdowns = runs.aggregateGenerationBreakdown(start, end);
    Summary summary = summarize(breakdowns);
    List<ProviderModelBreakdown> providerModels = providerModels(breakdowns);
    List<DailyTrend> daily = dailyTrends(runs.aggregateDailyGeneration(start, end));
    List<ChannelPerformance> channels =
        channelPerformance(publicationSnapshots.aggregateGeneratedContentPerformance(start, end));
    PublishedPerformance published = summarizePublished(channels);
    List<OperationalInsight> insights = buildInsights(summary, published);

    return new MonitoringReport(start, end, summary, providerModels, daily, published, insights);
  }

  private Summary summarize(List<GenerationBreakdown> rows) {
    long total = 0, succeeded = 0, rejected = 0, failed = 0, skipped = 0;
    long promptTokens = 0, completionTokens = 0;
    double latencyWeighted = 0, qualityWeighted = 0;
    long latencySamples = 0, qualitySamples = 0, costSamples = 0;
    BigDecimal cost = BigDecimal.ZERO;
    for (GenerationBreakdown row : rows) {
      long count = row.getRunCount();
      total += count;
      switch (row.getStatus()) {
        case "SUCCEEDED" -> succeeded += count;
        case "REJECTED" -> rejected += count;
        case "FAILED" -> failed += count;
        case "SKIPPED" -> skipped += count;
        default -> {}
      }
      promptTokens += value(row.getPromptTokens());
      completionTokens += value(row.getCompletionTokens());
      if (row.getAverageLatencyMillis() != null) {
        latencyWeighted += row.getAverageLatencyMillis() * count;
        latencySamples += count;
      }
      if (row.getAverageQualityScore() != null && row.getQualitySampleCount() > 0) {
        qualityWeighted += row.getAverageQualityScore() * row.getQualitySampleCount();
        qualitySamples += row.getQualitySampleCount();
      }
      if (row.getEstimatedCostUsd() != null) {
        cost = cost.add(row.getEstimatedCostUsd());
      }
      costSamples += row.getCostSampleCount();
    }
    return new Summary(
        total,
        succeeded,
        rejected,
        failed,
        skipped,
        percentage(succeeded, total),
        promptTokens,
        completionTokens,
        latencySamples == 0 ? null : round(latencyWeighted / latencySamples, 1),
        qualitySamples == 0 ? null : round(qualityWeighted / qualitySamples, 1),
        total > 0 && costSamples == total ? cost.setScale(6, RoundingMode.HALF_UP) : null,
        costSamples,
        percentage(costSamples, total));
  }

  private List<ProviderModelBreakdown> providerModels(List<GenerationBreakdown> rows) {
    Map<String, MutableProviderModel> grouped = new LinkedHashMap<>();
    for (GenerationBreakdown row : rows) {
      String key = row.getProvider() + "\u0000" + row.getModel();
      MutableProviderModel item =
          grouped.computeIfAbsent(
              key, ignored -> new MutableProviderModel(row.getProvider(), row.getModel()));
      item.add(row);
    }
    return grouped.values().stream().map(MutableProviderModel::toResult).toList();
  }

  private List<DailyTrend> dailyTrends(List<GenerationDailyAggregate> rows) {
    Map<LocalDate, MutableDaily> grouped = new LinkedHashMap<>();
    for (GenerationDailyAggregate row : rows) {
      MutableDaily item =
          grouped.computeIfAbsent(
              row.getActivityDate(), ignored -> new MutableDaily(row.getActivityDate()));
      item.add(row.getStatus(), row.getRunCount());
    }
    return grouped.values().stream().map(MutableDaily::toResult).toList();
  }

  private List<ChannelPerformance> channelPerformance(
      List<GeneratedContentPerformanceAggregate> rows) {
    List<ChannelPerformance> result = new ArrayList<>();
    for (GeneratedContentPerformanceAggregate row : rows) {
      long interactions =
          Math.addExact(Math.addExact(row.getReactions(), row.getForwards()), row.getComments());
      result.add(
          new ChannelPerformance(
              row.getChannelId(),
              row.getPublicationCount(),
              row.getViews(),
              row.getReactions(),
              row.getForwards(),
              row.getComments(),
              interactions,
              percentage(interactions, row.getViews())));
    }
    return List.copyOf(result);
  }

  private PublishedPerformance summarizePublished(List<ChannelPerformance> channels) {
    long publications = 0, views = 0, reactions = 0, forwards = 0, comments = 0;
    for (ChannelPerformance channel : channels) {
      publications += channel.publicationCount();
      views = Math.addExact(views, channel.views());
      reactions = Math.addExact(reactions, channel.reactions());
      forwards = Math.addExact(forwards, channel.forwards());
      comments = Math.addExact(comments, channel.comments());
    }
    long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
    return new PublishedPerformance(
        publications,
        views,
        reactions,
        forwards,
        comments,
        interactions,
        percentage(interactions, views),
        List.copyOf(channels));
  }

  private List<OperationalInsight> buildInsights(Summary summary, PublishedPerformance published) {
    List<OperationalInsight> insights = new ArrayList<>();
    if (summary.totalRuns() == 0) {
      insights.add(
          new OperationalInsight(
              "NO_GENERATION_DATA",
              "INFO",
              "Chưa có lượt sinh nội dung trong khoảng thời gian này.",
              "Kiểm tra lịch chạy, hàng đợi nội dung và bộ lọc thời gian."));
      return List.copyOf(insights);
    }
    if (summary.successRatePercent() < 70.0) {
      insights.add(
          new OperationalInsight(
              "LOW_SUCCESS_RATE",
              "CRITICAL",
              "Tỷ lệ sinh nội dung thành công dưới 70%.",
              "Kiểm tra lỗi provider, timeout, giới hạn token và trạng thái circuit breaker."));
    } else if (summary.successRatePercent() < 90.0) {
      insights.add(
          new OperationalInsight(
              "SUCCESS_RATE_DEGRADED",
              "WARNING",
              "Tỷ lệ sinh nội dung thành công dưới ngưỡng vận hành 90%.",
              "Theo dõi nhóm lỗi theo provider/model và rà soát các lần sinh bị từ chối."));
    }
    if (summary.failed() > 0) {
      insights.add(
          new OperationalInsight(
              "GENERATION_FAILURES",
              "WARNING",
              summary.failed() + " lượt sinh nội dung thất bại trong kỳ báo cáo.",
              "Đối chiếu log theo provider/model và phân loại lỗi có thể thử lại."));
    }
    if (summary.costCoveragePercent() < 100.0) {
      insights.add(
          new OperationalInsight(
              "INCOMPLETE_COST_TELEMETRY",
              "WARNING",
              "Dữ liệu chi phí chưa bao phủ toàn bộ lượt sinh.",
              "Cấu hình đơn giá đúng model và bảo đảm provider trả usage token."));
    }
    if (summary.averageQualityScore() != null && summary.averageQualityScore() < 70.0) {
      insights.add(
          new OperationalInsight(
              "LOW_EDITORIAL_QUALITY",
              "WARNING",
              "Điểm chất lượng biên tập trung bình dưới 70.",
              "Rà soát evidence, cấu trúc bài, độ rõ ràng và quy trình duyệt biên tập."));
    }
    if (summary.averageLatencyMillis() != null && summary.averageLatencyMillis() > 10000.0) {
      insights.add(
          new OperationalInsight(
              "HIGH_GENERATION_LATENCY",
              "WARNING",
              "Độ trễ sinh nội dung trung bình vượt 10 giây.",
              "Kiểm tra độ trễ provider, timeout, kích thước prompt và tải đồng thời."));
    }
    if (published.publicationCount() > 0 && published.views() == 0) {
      insights.add(
          new OperationalInsight(
              "MISSING_VIEW_TELEMETRY",
              "INFO",
              "Đã có bài phân phối nhưng chưa ghi nhận lượt xem.",
              "Kiểm tra kết nối thu thập snapshot và quyền truy cập số liệu của kênh."));
    }
    if (insights.isEmpty()) {
      insights.add(
          new OperationalInsight(
              "GENERATION_HEALTHY",
              "INFO",
              "Các chỉ số vận hành chính đang nằm trong ngưỡng theo dõi.",
              "Tiếp tục theo dõi chất lượng nội dung và hiệu quả từng kênh."));
    }
    return List.copyOf(insights);
  }

  private static long value(Long value) {
    return value == null ? 0 : value;
  }

  private static Double percentage(long numerator, long denominator) {
    if (denominator == 0) return 0.0;
    return round(numerator * 100.0 / denominator, 2);
  }

  private static double round(double value, int scale) {
    return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
  }

  private static final class MutableProviderModel {
    private final String provider;
    private final String model;
    private long total, succeeded, rejected, failed, skipped, prompt, completion;
    private double latencyWeighted, qualityWeighted;
    private long latencyCount, qualityCount;
    private BigDecimal cost = BigDecimal.ZERO;
    private long costSamples;

    private MutableProviderModel(String provider, String model) {
      this.provider = provider;
      this.model = model;
    }

    private void add(GenerationBreakdown row) {
      long count = row.getRunCount();
      total += count;
      switch (row.getStatus()) {
        case "SUCCEEDED" -> succeeded += count;
        case "REJECTED" -> rejected += count;
        case "FAILED" -> failed += count;
        case "SKIPPED" -> skipped += count;
        default -> {}
      }
      prompt += value(row.getPromptTokens());
      completion += value(row.getCompletionTokens());
      if (row.getAverageLatencyMillis() != null) {
        latencyWeighted += row.getAverageLatencyMillis() * count;
        latencyCount += count;
      }
      if (row.getAverageQualityScore() != null && row.getQualitySampleCount() > 0) {
        qualityWeighted += row.getAverageQualityScore() * row.getQualitySampleCount();
        qualityCount += row.getQualitySampleCount();
      }
      if (row.getEstimatedCostUsd() != null) {
        cost = cost.add(row.getEstimatedCostUsd());
      }
      costSamples += row.getCostSampleCount();
    }

    private ProviderModelBreakdown toResult() {
      return new ProviderModelBreakdown(
          provider,
          model,
          total,
          succeeded,
          rejected,
          failed,
          skipped,
          prompt,
          completion,
          succeeded == 0 ? 0.0 : percentage(succeeded, total),
          latencyCount == 0 ? null : round(latencyWeighted / latencyCount, 1),
          qualityCount == 0 ? null : round(qualityWeighted / qualityCount, 1),
          total > 0 && costSamples == total ? cost.setScale(6, RoundingMode.HALF_UP) : null,
          costSamples,
          percentage(costSamples, total));
    }
  }

  private static final class MutableDaily {
    private final LocalDate date;
    private long total, succeeded, rejected, failed, skipped;

    private MutableDaily(LocalDate date) {
      this.date = date;
    }

    private void add(String status, long count) {
      total += count;
      switch (status) {
        case "SUCCEEDED" -> succeeded += count;
        case "REJECTED" -> rejected += count;
        case "FAILED" -> failed += count;
        case "SKIPPED" -> skipped += count;
        default -> {}
      }
    }

    private DailyTrend toResult() {
      return new DailyTrend(date, total, succeeded, rejected, failed, skipped);
    }
  }

  public record MonitoringReport(
      Instant from,
      Instant to,
      Summary summary,
      List<ProviderModelBreakdown> providerModels,
      List<DailyTrend> daily,
      PublishedPerformance publishedPerformance,
      List<OperationalInsight> insights) {}

  public record OperationalInsight(
      String code, String severity, String message, String recommendation) {}

  public record Summary(
      long totalRuns,
      long succeeded,
      long rejected,
      long failed,
      long skipped,
      double successRatePercent,
      long promptTokens,
      long completionTokens,
      Double averageLatencyMillis,
      Double averageQualityScore,
      BigDecimal estimatedCostUsd,
      long costCoverageRuns,
      double costCoveragePercent) {}

  public record ProviderModelBreakdown(
      String provider,
      String model,
      long totalRuns,
      long succeeded,
      long rejected,
      long failed,
      long skipped,
      long promptTokens,
      long completionTokens,
      double successRatePercent,
      Double averageLatencyMillis,
      Double averageQualityScore,
      BigDecimal estimatedCostUsd,
      long costCoverageRuns,
      double costCoveragePercent) {}

  public record DailyTrend(
      LocalDate date, long totalRuns, long succeeded, long rejected, long failed, long skipped) {}

  public record PublishedPerformance(
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      long interactions,
      double engagementRatePercent,
      List<ChannelPerformance> channels) {}

  public record ChannelPerformance(
      String channelId,
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      long interactions,
      double engagementRatePercent) {}
}
