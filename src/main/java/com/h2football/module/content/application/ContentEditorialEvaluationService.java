package com.h2football.module.content.application;

import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class ContentEditorialEvaluationService {
  private static final int PUBLISHABLE_THRESHOLD = 75;

  public Evaluation evaluate(
      String title, String body, ContentEvidenceValidator.ValidationResult validation) {
    DetailedEvaluation detailed = evaluateDetailed(title, body, validation);
    return new Evaluation(
        detailed.score(),
        detailed.publishableForReview(),
        detailed.dimensions().stream().map(DimensionScore::code).toList());
  }

  /**
   * Evaluates editorial quality across factual grounding, title, structure, readability and
   * social-format suitability. Scores are deterministic and do not infer audience sentiment.
   */
  public DetailedEvaluation evaluateDetailed(
      String title, String body, ContentEvidenceValidator.ValidationResult validation) {
    if (title == null || body == null || validation == null) {
      throw new IllegalArgumentException("Content and validation result are required");
    }

    List<DimensionScore> dimensions = new ArrayList<>();
    dimensions.add(new DimensionScore("FACTUAL_GROUNDING", validation.valid() ? 100 : 0, 35));
    dimensions.add(new DimensionScore("TITLE_QUALITY", titleScore(title), 15));
    dimensions.add(new DimensionScore("STRUCTURE", structureScore(body), 20));
    dimensions.add(new DimensionScore("READABILITY", readabilityScore(body), 15));
    dimensions.add(new DimensionScore("SOCIAL_FORMAT_FIT", socialFitScore(body), 15));

    int weightedScore =
        (int)
            Math.round(
                dimensions.stream()
                        .mapToDouble(dimension -> dimension.score() * dimension.weight())
                        .sum()
                    / 100.0);
    List<String> recommendations =
        dimensions.stream()
            .filter(dimension -> dimension.score() < 80)
            .map(dimension -> recommendation(dimension.code()))
            .toList();
    return new DetailedEvaluation(
        weightedScore,
        weightedScore >= PUBLISHABLE_THRESHOLD,
        List.copyOf(dimensions),
        recommendations);
  }

  private int titleScore(String title) {
    int score = 100;
    if (title.isBlank()) return 0;
    if (title.length() < 20) score -= 25;
    if (title.length() > 120) score -= 25;
    if (title.equals(title.toUpperCase(java.util.Locale.ROOT)) && title.length() > 12) score -= 10;
    return Math.max(0, score);
  }

  private int structureScore(String body) {
    String[] paragraphs = body.trim().split("(?:\\r?\\n){2,}");
    int score = 100;
    if (paragraphs.length < 3) score -= 35;
    if (paragraphs.length > 12) score -= 20;
    long emptyLines = body.lines().filter(String::isBlank).count();
    if (emptyLines > 12) score -= 15;
    return Math.max(0, score);
  }

  private int readabilityScore(String body) {
    String normalized = body.trim();
    if (normalized.isEmpty()) return 0;
    String[] sentences = normalized.split("(?<=[.!?])\\s+");
    double averageWords =
        java.util.Arrays.stream(sentences)
            .mapToInt(sentence -> sentence.trim().split("\\s+").length)
            .average()
            .orElse(0);
    if (averageWords <= 24) return 100;
    if (averageWords <= 32) return 85;
    if (averageWords <= 40) return 70;
    return 55;
  }

  private int socialFitScore(String body) {
    int length = body.trim().length();
    if (length >= 250 && length <= 3500) return 100;
    if (length >= 180 && length <= 4500) return 80;
    if (length < 100 || length > 6000) return 45;
    return 65;
  }

  private String recommendation(String dimension) {
    return switch (dimension) {
      case "FACTUAL_GROUNDING" ->
          "Kiểm tra lại mọi số liệu và bảo đảm từng nhận định được hỗ trợ bởi evidence.";
      case "TITLE_QUALITY" ->
          "Viết tiêu đề ngắn gọn, mô tả đúng trọng tâm và phù hợp giới hạn hiển thị.";
      case "STRUCTURE" -> "Chia nội dung thành các đoạn rõ ràng, có mở đầu, phân tích và kết luận.";
      case "READABILITY" ->
          "Rút gọn câu dài và ưu tiên cách diễn đạt dễ đọc trên thiết bị di động.";
      case "SOCIAL_FORMAT_FIT" -> "Điều chỉnh độ dài để phù hợp định dạng phân phối dự kiến.";
      default -> "Rà soát chất lượng biên tập trước khi gửi duyệt.";
    };
  }

  public record Evaluation(int score, boolean publishableForReview, List<String> dimensions) {}

  public record DimensionScore(String code, int score, int weight) {}

  public record DetailedEvaluation(
      int score,
      boolean publishableForReview,
      List<DimensionScore> dimensions,
      List<String> recommendations) {
    public DetailedEvaluation {
      dimensions = List.copyOf(dimensions);
      recommendations = List.copyOf(recommendations);
    }
  }
}
