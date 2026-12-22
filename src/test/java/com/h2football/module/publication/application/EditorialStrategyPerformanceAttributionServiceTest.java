package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EditorialStrategyPerformanceAttributionServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");

  @Mock private PublicationPerformanceSnapshotRepository snapshots;
  private EditorialStrategyPerformanceAttributionService service;

  @BeforeEach
  void setUp() {
    service =
        new EditorialStrategyPerformanceAttributionService(
            snapshots, Clock.fixed(NOW, ZoneOffset.UTC), 2);
  }

  @Test
  void attributesPerformanceByStrategyVersionAndChannelAndComparesQualifiedProfiles() {
    var first = snapshot(1L, 17L, "telegram-main", 100, 10);
    var second = snapshot(2L, 17L, "telegram-main", 100, 10);
    var third = snapshot(3L, 18L, "telegram-main", 100, 20);
    var fourth = snapshot(4L, 18L, "telegram-main", 100, 20);
    var baseline = snapshot(5L, null, "telegram-main", 100, 5);
    when(snapshots
            .findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(first, second, third, fourth, baseline));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.cohorts()).hasSize(3);
    assertThat(report.cohorts())
        .filteredOn(
            EditorialStrategyPerformanceAttributionService.StrategyAttribution::comparisonEligible)
        .hasSize(2);
    assertThat(report.cohorts())
        .filteredOn(cohort -> Long.valueOf(18L).equals(cohort.strategyProfileVersion()))
        .singleElement()
        .satisfies(
            cohort -> {
              assertThat(cohort.interactionRatePercent()).isEqualTo(20.0);
              assertThat(cohort.sampleSizeQualified()).isTrue();
              assertThat(cohort.qualifiedProfileCount()).isEqualTo(2);
            });
    assertThat(report.interpretationNote()).contains("không chứng minh");
  }

  @Test
  void doesNotClaimComparisonWhenOnlyOneProfileHasEnoughSamples() {
    var first = snapshot(1L, 17L, "telegram-main", 100, 10);
    var second = snapshot(2L, 17L, "telegram-main", 100, 10);
    when(snapshots
            .findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(first, second));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.cohorts())
        .singleElement()
        .satisfies(
            cohort -> {
              assertThat(cohort.sampleSizeQualified()).isTrue();
              assertThat(cohort.comparisonEligible()).isFalse();
            });
  }

  @Test
  void rejectsRangesLongerThanNinetyThreeDays() {
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(94L * 86400), NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private PublicationPerformanceSnapshot snapshot(
      Long id, Long profileVersion, String channel, long views, long reactions) {
    ContentDraft draft = mock(ContentDraft.class);
    Publication publication = mock(Publication.class);
    PublicationPerformanceSnapshot snapshot = mock(PublicationPerformanceSnapshot.class);
    when(draft.getStrategyProfileVersion()).thenReturn(profileVersion);
    when(publication.getId()).thenReturn(id);
    when(publication.getStatus()).thenReturn(PublicationStatus.PUBLISHED);
    when(publication.getPublishedAt()).thenReturn(NOW.minusSeconds(3600));
    when(publication.getChannelId()).thenReturn(channel);
    when(publication.getDraft()).thenReturn(draft);
    when(snapshot.getPublication()).thenReturn(publication);
    when(snapshot.getViews()).thenReturn(views);
    when(snapshot.getReactions()).thenReturn(reactions);
    when(snapshot.getForwards()).thenReturn(0L);
    when(snapshot.getComments()).thenReturn(0L);
    return snapshot;
  }
}
