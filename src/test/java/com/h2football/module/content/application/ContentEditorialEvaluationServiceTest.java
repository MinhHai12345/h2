package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ContentEditorialEvaluationServiceTest {
  private final ContentEditorialEvaluationService service = new ContentEditorialEvaluationService();

  @Test
  void scoresWellStructuredSocialCopy() {
    var validation = new ContentEvidenceValidator.ValidationResult(true, List.of());
    var result =
        service.evaluate(
            "Phân tích dữ liệu trận đấu hôm nay",
            "Đoạn mở đầu cung cấp bối cảnh dữ liệu và giải thích các chỉ số.\n\n"
                + "Phần tiếp theo trình bày xG, xác suất và phong độ EMA từ snapshot.\n\n"
                + "Kết luận nêu rõ đây là ước lượng của mô hình, không phải kết quả chắc chắn.",
            validation);
    assertThat(result.score()).isGreaterThanOrEqualTo(75);
    assertThat(result.publishableForReview()).isTrue();
  }

  @Test
  void detailedEvaluationReturnsWeightedDimensionsAndActionableRecommendations() {
    var validation =
        new ContentEvidenceValidator.ValidationResult(false, List.of("UNSUPPORTED_NUMERIC_CLAIM"));
    var result =
        service.evaluateDetailed("Phân tích dữ liệu trận đấu", "Một câu ngắn.", validation);

    assertThat(result.score()).isLessThan(75);
    assertThat(result.publishableForReview()).isFalse();
    assertThat(result.dimensions())
        .extracting(ContentEditorialEvaluationService.DimensionScore::code)
        .containsExactly(
            "FACTUAL_GROUNDING", "TITLE_QUALITY", "STRUCTURE", "READABILITY", "SOCIAL_FORMAT_FIT");
    assertThat(result.recommendations())
        .contains("Kiểm tra lại mọi số liệu và bảo đảm từng nhận định được hỗ trợ bởi evidence.");
  }

  @Test
  void blocksContentWithFailedEvidenceValidation() {
    var validation =
        new ContentEvidenceValidator.ValidationResult(false, List.of("UNSUPPORTED_NUMERIC_CLAIM"));
    var result = service.evaluate("Phân tích dữ liệu trận đấu", "Nội dung ngắn.", validation);
    assertThat(result.publishableForReview()).isFalse();
  }
}
