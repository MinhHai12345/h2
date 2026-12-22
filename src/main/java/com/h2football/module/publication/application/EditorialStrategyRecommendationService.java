package com.h2football.module.publication.application;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EditorialStrategyRecommendationService {
  private final ContentPerformanceIntelligenceService intelligence;

  public EditorialStrategyRecommendationService(
      ContentPerformanceIntelligenceService intelligence) {
    this.intelligence = intelligence;
  }

  public StrategyReport recommend(Instant from, Instant to) {
    ContentPerformanceIntelligenceService.IntelligenceReport report = intelligence.report(from, to);
    List<Recommendation> recommendations =
        report.pillars().stream()
            .filter(ContentPerformanceIntelligenceService.PillarPerformance::sampleSizeQualified)
            .filter(pillar -> !"UNCLASSIFIED".equals(pillar.pillarType()))
            .sorted(
                Comparator.comparingDouble(
                        ContentPerformanceIntelligenceService.PillarPerformance
                            ::interactionRatePercent)
                    .reversed()
                    .thenComparing(
                        Comparator.comparingLong(
                                ContentPerformanceIntelligenceService.PillarPerformance::views)
                            .reversed())
                    .thenComparing(
                        ContentPerformanceIntelligenceService.PillarPerformance::pillarType))
            .map(this::toRecommendation)
            .toList();

    boolean sufficientData = !recommendations.isEmpty();
    String guidance =
        sufficientData
            ? "Ưu tiên thử nghiệm các pillar đủ mẫu có interaction rate cao; tiếp tục theo dõi trước khi thay đổi lịch sản xuất dài hạn."
            : "Chưa có nhóm nội dung đủ mẫu để đưa ra ưu tiên đáng tin cậy; tiếp tục thu thập phản hồi và giữ chiến lược hiện tại.";
    return new StrategyReport(
        report.from(),
        report.to(),
        report.minimumSampleSize(),
        sufficientData,
        guidance,
        recommendations);
  }

  private Recommendation toRecommendation(
      ContentPerformanceIntelligenceService.PillarPerformance pillar) {
    String format =
        switch (pillar.pillarType()) {
          case "EXPECTED_GOALS" -> "INFOGRAPHIC";
          case "FORM_COMPARISON" -> "CAROUSEL";
          case "OUTCOME_DISTRIBUTION" -> "DATA_STORY";
          case "GOALS_PROFILE" -> "SHORT_VIDEO";
          case "MATCH_ATTRACTIVENESS" -> "EDITORIAL_POST";
          default -> "EDITORIAL_TEST";
        };
    String action =
        switch (pillar.pillarType()) {
          case "EXPECTED_GOALS" ->
              "Thử nghiệm nội dung trực quan giải thích xG và chất lượng cơ hội.";
          case "FORM_COMPARISON" ->
              "Thử nghiệm carousel so sánh phong độ EMA, kèm số trận làm ngữ cảnh.";
          case "OUTCOME_DISTRIBUTION" ->
              "Thử nghiệm data story giải thích phân phối xác suất và giới hạn mô hình.";
          case "GOALS_PROFILE" ->
              "Thử nghiệm video ngắn giải thích hồ sơ bàn thắng bằng chỉ số thống kê.";
          case "MATCH_ATTRACTIVENESS" ->
              "Thử nghiệm bài biên tập giải thích các yếu tố cấu thành MAI.";
          default -> "Thử nghiệm một góc tiếp cận biên tập mới.";
        };
    return new Recommendation(
        pillar.pillarType(),
        format,
        action,
        pillar.publicationCount(),
        pillar.views(),
        pillar.interactionRatePercent(),
        pillar.minimumSampleSize(),
        "QUALIFIED_FOR_EXPLORATORY_COMPARISON");
  }

  public record Recommendation(
      String pillarType,
      String suggestedFormat,
      String recommendedAction,
      long publicationCount,
      long views,
      double interactionRatePercent,
      int minimumSampleSize,
      String evidenceLevel) {}

  public record StrategyReport(
      Instant from,
      Instant to,
      int minimumSampleSize,
      boolean sufficientData,
      String editorialGuidance,
      List<Recommendation> recommendations) {
    public StrategyReport {
      recommendations = List.copyOf(recommendations);
    }
  }
}
