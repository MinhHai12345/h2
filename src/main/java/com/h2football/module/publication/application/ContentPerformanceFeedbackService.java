package com.h2football.module.publication.application;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentPerformanceFeedbackService {
  private final ContentPerformanceIntelligenceService intelligence;
  private final ChannelContentVersionPerformanceService versions;

  public ContentPerformanceFeedbackService(
      ContentPerformanceIntelligenceService intelligence,
      ChannelContentVersionPerformanceService versions) {
    this.intelligence = intelligence;
    this.versions = versions;
  }

  public FeedbackBrief generate(Instant from, Instant to) {
    ContentPerformanceIntelligenceService.IntelligenceReport pillarReport =
        intelligence.report(from, to);
    ChannelContentVersionPerformanceService.VersionComparisonReport versionReport =
        versions.report(pillarReport.from(), pillarReport.to());

    List<PillarFeedback> pillarFeedback =
        pillarReport.pillars().stream()
            .filter(pillar -> !"UNCLASSIFIED".equals(pillar.pillarType()))
            .sorted(
                Comparator.comparing(
                        ContentPerformanceIntelligenceService.PillarPerformance
                            ::sampleSizeQualified)
                    .reversed()
                    .thenComparing(
                        ContentPerformanceIntelligenceService.PillarPerformance
                            ::interactionRatePercent,
                        Comparator.reverseOrder())
                    .thenComparing(
                        ContentPerformanceIntelligenceService.PillarPerformance::views,
                        Comparator.reverseOrder())
                    .thenComparing(
                        ContentPerformanceIntelligenceService.PillarPerformance::pillarType))
            .map(this::toPillarFeedback)
            .toList();

    List<RevisionFeedback> revisionFeedback =
        versionReport.variants().stream()
            .filter(ChannelContentVersionPerformanceService.VersionVariant::comparisonEligible)
            .map(this::toRevisionFeedback)
            .toList();

    boolean enoughPillarEvidence =
        pillarFeedback.stream().anyMatch(PillarFeedback::sampleSizeQualified);
    boolean enoughRevisionEvidence = !revisionFeedback.isEmpty();
    String overallGuidance;
    if (enoughPillarEvidence || enoughRevisionEvidence) {
      overallGuidance =
          "Sử dụng các nhóm đủ mẫu làm giả thuyết cho vòng nội dung tiếp theo; kiểm chứng lại qua các kỳ đo mới trước khi thay đổi chiến lược dài hạn.";
    } else {
      overallGuidance =
          "Chưa đủ dữ liệu để điều chỉnh chiến lược nội dung. Tiếp tục thu thập quan sát và giữ nguyên quy trình biên tập hiện tại.";
    }

    return new FeedbackBrief(
        pillarReport.from(),
        pillarReport.to(),
        pillarReport.minimumSampleSize(),
        enoughPillarEvidence || enoughRevisionEvidence,
        overallGuidance,
        pillarFeedback,
        revisionFeedback,
        "Các số liệu phản ánh tương quan quan sát; không chứng minh quan hệ nhân quả. "
            + "So sánh revision chỉ hợp lệ trong cùng channel, model version và template version.");
  }

  private PillarFeedback toPillarFeedback(
      ContentPerformanceIntelligenceService.PillarPerformance pillar) {
    String action =
        switch (pillar.pillarType()) {
          case "EXPECTED_GOALS" ->
              "Tiếp tục thử nghiệm nội dung giải thích xG bằng biểu đồ và tình huống trận đấu.";
          case "FORM_COMPARISON" ->
              "Thử nghiệm nội dung so sánh chỉ số phong độ, nêu rõ số trận trong mẫu.";
          case "OUTCOME_DISTRIBUTION" ->
              "Giải thích phân phối xác suất và các giới hạn của mô hình bằng ví dụ dễ hiểu.";
          case "GOALS_PROFILE" ->
              "Thử nghiệm định dạng ngắn giải thích hồ sơ bàn thắng bằng dữ liệu.";
          case "MATCH_ATTRACTIVENESS" ->
              "Làm rõ các thành phần cấu thành chỉ số MAI và cách diễn giải.";
          default -> "Thu thập thêm dữ liệu trước khi đề xuất thay đổi.";
        };
    String evidenceStatus =
        pillar.sampleSizeQualified() ? "SUFFICIENT_FOR_EXPLORATORY_REVIEW" : "INSUFFICIENT_SAMPLE";
    return new PillarFeedback(
        pillar.pillarType(),
        pillar.publicationCount(),
        pillar.views(),
        pillar.interactionRatePercent(),
        pillar.minimumSampleSize(),
        pillar.sampleSizeQualified(),
        evidenceStatus,
        action);
  }

  private RevisionFeedback toRevisionFeedback(
      ChannelContentVersionPerformanceService.VersionVariant variant) {
    return new RevisionFeedback(
        variant.channelId(),
        variant.modelVersion(),
        variant.templateVersion(),
        variant.revision(),
        variant.publicationCount(),
        variant.views(),
        variant.interactionRatePercent(),
        variant.qualifiedVariantCount(),
        "Đưa revision này vào vòng đánh giá biên tập tiếp theo trong cùng nhóm channel/model/template; không tự động chọn làm mặc định.");
  }

  public record PillarFeedback(
      String pillarType,
      long publicationCount,
      long views,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified,
      String evidenceStatus,
      String suggestedNextAction) {}

  public record RevisionFeedback(
      String channelId,
      String modelVersion,
      String templateVersion,
      int revision,
      long publicationCount,
      long views,
      double interactionRatePercent,
      long qualifiedVariantCount,
      String suggestedNextAction) {}

  public record FeedbackBrief(
      Instant from,
      Instant to,
      int minimumSampleSize,
      boolean sufficientEvidence,
      String overallGuidance,
      List<PillarFeedback> pillars,
      List<RevisionFeedback> revisionComparisons,
      String interpretationNote) {
    public FeedbackBrief {
      pillars = List.copyOf(pillars);
      revisionComparisons = List.copyOf(revisionComparisons);
    }
  }
}
