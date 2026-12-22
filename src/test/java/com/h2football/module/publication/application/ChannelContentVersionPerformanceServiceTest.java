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
class ChannelContentVersionPerformanceServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");

  @Mock private PublicationPerformanceSnapshotRepository snapshots;
  private ChannelContentVersionPerformanceService service;

  @BeforeEach
  void setUp() {
    service =
        new ChannelContentVersionPerformanceService(snapshots, Clock.fixed(NOW, ZoneOffset.UTC), 2);
  }

  @Test
  void comparesRevisionVariantsWithinSameChannelAndVersionFamily() {
    var first = snapshot(1L, "channel-a", 1, 100, 10);
    var second = snapshot(2L, "channel-a", 1, 100, 10);
    var third = snapshot(3L, "channel-a", 2, 100, 20);
    var fourth = snapshot(4L, "channel-a", 2, 100, 20);
    when(snapshots
            .findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(first, second, third, fourth));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.variants()).hasSize(2);
    assertThat(report.variants())
        .allSatisfy(
            variant -> {
              assertThat(variant.sampleSizeQualified()).isTrue();
              assertThat(variant.comparisonEligible()).isTrue();
              assertThat(variant.qualifiedVariantCount()).isEqualTo(2);
            });
    assertThat(report.variants().get(0).revision()).isEqualTo(2);
    assertThat(report.variants().get(0).interactionRatePercent()).isEqualTo(20.0);
  }

  @Test
  void doesNotClaimComparisonWhenOnlyOneRevisionHasEnoughSamples() {
    var first = snapshot(1L, "channel-a", 1, 100, 10);
    var second = snapshot(2L, "channel-a", 1, 100, 10);
    var third = snapshot(3L, "channel-a", 2, 100, 20);
    when(snapshots
            .findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(first, second, third));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.variants()).hasSize(2);
    assertThat(report.variants())
        .filteredOn(ChannelContentVersionPerformanceService.VersionVariant::sampleSizeQualified)
        .singleElement()
        .satisfies(variant -> assertThat(variant.comparisonEligible()).isFalse());
  }

  @Test
  void rejectsReportingRangeBeyondNinetyThreeDays() {
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(94L * 86400), NOW))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private PublicationPerformanceSnapshot snapshot(
      Long id, String channel, int revision, long views, long reactions) {
    ContentDraft draft = mock(ContentDraft.class);
    Publication publication = mock(Publication.class);
    PublicationPerformanceSnapshot snapshot = mock(PublicationPerformanceSnapshot.class);
    when(draft.getModelVersion()).thenReturn("model-v1");
    when(draft.getTemplateVersion()).thenReturn("template-v1");
    when(draft.getRevision()).thenReturn(revision);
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
