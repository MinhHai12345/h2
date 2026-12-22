package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class EditorialStrategyRecommendationServiceTest {
  private final ContentPerformanceIntelligenceService intelligence =
      mock(ContentPerformanceIntelligenceService.class);
  private final EditorialStrategyRecommendationService service =
      new EditorialStrategyRecommendationService(intelligence);

  @Test
  void ranksQualifiedPillarsByInteractionRateAndExcludesUnqualifiedGroups() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-08T00:00:00Z");
    var xg =
        new ContentPerformanceIntelligenceService.PillarPerformance(
            "EXPECTED_GOALS", 8, 1000, 50, 10, 5, 6.5, 5, true);
    var form =
        new ContentPerformanceIntelligenceService.PillarPerformance(
            "FORM_COMPARISON", 7, 900, 30, 10, 5, 5.0, 5, true);
    var lowSample =
        new ContentPerformanceIntelligenceService.PillarPerformance(
            "GOALS_PROFILE", 2, 800, 50, 10, 5, 8.1, 5, false);
    when(intelligence.report(from, to))
        .thenReturn(
            new ContentPerformanceIntelligenceService.IntelligenceReport(
                from, to, 5, List.of(form, lowSample, xg)));

    var report = service.recommend(from, to);

    assertThat(report.sufficientData()).isTrue();
    assertThat(report.recommendations())
        .extracting(EditorialStrategyRecommendationService.Recommendation::pillarType)
        .containsExactly("EXPECTED_GOALS", "FORM_COMPARISON");
    assertThat(report.recommendations().get(0).suggestedFormat()).isEqualTo("INFOGRAPHIC");
  }

  @Test
  void returnsCautiousGuidanceWhenNoPillarMeetsSampleThreshold() {
    Instant from = Instant.parse("2026-12-01T00:00:00Z");
    Instant to = Instant.parse("2026-12-08T00:00:00Z");
    when(intelligence.report(from, to))
        .thenReturn(
            new ContentPerformanceIntelligenceService.IntelligenceReport(
                from,
                to,
                5,
                List.of(
                    new ContentPerformanceIntelligenceService.PillarPerformance(
                        "UNCLASSIFIED", 2, 100, 5, 0, 0, 5.0, 5, false))));

    var report = service.recommend(from, to);

    assertThat(report.sufficientData()).isFalse();
    assertThat(report.recommendations()).isEmpty();
    assertThat(report.editorialGuidance()).contains("Chưa có nhóm nội dung đủ mẫu");
  }
}
