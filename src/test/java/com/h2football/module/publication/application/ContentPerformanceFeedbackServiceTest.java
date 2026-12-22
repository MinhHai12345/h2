package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class ContentPerformanceFeedbackServiceTest {
  private final ContentPerformanceIntelligenceService intelligence =
      mock(ContentPerformanceIntelligenceService.class);
  private final ChannelContentVersionPerformanceService versions =
      mock(ChannelContentVersionPerformanceService.class);
  private final ContentPerformanceFeedbackService service =
      new ContentPerformanceFeedbackService(intelligence, versions);

  @Test
  void combinesQualifiedPillarEvidenceAndComparableRevisionFeedback() {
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
                        "EXPECTED_GOALS", 8, 1000, 50, 10, 5, 6.5, 5, true))));
    when(versions.report(from, to))
        .thenReturn(
            new ChannelContentVersionPerformanceService.VersionComparisonReport(
                from,
                to,
                5,
                List.of(
                    new ChannelContentVersionPerformanceService.VersionVariant(
                        "channel-a",
                        "model-v1",
                        "template-v1",
                        2,
                        6,
                        900,
                        45,
                        5,
                        3,
                        5.9,
                        5,
                        true,
                        true,
                        2))));

    var brief = service.generate(from, to);

    assertThat(brief.sufficientEvidence()).isTrue();
    assertThat(brief.pillars())
        .singleElement()
        .satisfies(
            pillar -> {
              assertThat(pillar.pillarType()).isEqualTo("EXPECTED_GOALS");
              assertThat(pillar.evidenceStatus()).isEqualTo("SUFFICIENT_FOR_EXPLORATORY_REVIEW");
            });
    assertThat(brief.revisionComparisons())
        .singleElement()
        .satisfies(
            revision -> {
              assertThat(revision.channelId()).isEqualTo("channel-a");
              assertThat(revision.revision()).isEqualTo(2);
            });
    assertThat(brief.interpretationNote()).contains("không chứng minh quan hệ nhân quả");
  }

  @Test
  void providesConservativeGuidanceWhenNoEvidenceMeetsThreshold() {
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
                        "FORM_COMPARISON", 2, 100, 4, 0, 0, 4.0, 5, false))));
    when(versions.report(from, to))
        .thenReturn(
            new ChannelContentVersionPerformanceService.VersionComparisonReport(
                from, to, 5, List.of()));

    var brief = service.generate(from, to);

    assertThat(brief.sufficientEvidence()).isFalse();
    assertThat(brief.revisionComparisons()).isEmpty();
    assertThat(brief.overallGuidance()).contains("Chưa đủ dữ liệu");
  }
}
