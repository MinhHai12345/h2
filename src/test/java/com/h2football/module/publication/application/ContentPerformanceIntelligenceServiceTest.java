package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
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
class ContentPerformanceIntelligenceServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");

  @Mock private PublicationPerformanceSnapshotRepository snapshots;
  private ContentPerformanceIntelligenceService service;

  @BeforeEach
  void setUp() {
    service =
        new ContentPerformanceIntelligenceService(snapshots, Clock.fixed(NOW, ZoneOffset.UTC), 2);
  }

  @Test
  void groupsLatestPublishedObservationsByEvidencePillarAndQualifiesSamples() {
    PublicationPerformanceSnapshot first = snapshot(1L, "home_xg", 100, 8);
    PublicationPerformanceSnapshot second = snapshot(2L, "away_xg", 200, 12);
    when(snapshots
            .findAllByObservedAtLessThanAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(first, second));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.pillars()).hasSize(1);
    var pillar = report.pillars().get(0);
    assertThat(pillar.pillarType()).isEqualTo("EXPECTED_GOALS");
    assertThat(pillar.publicationCount()).isEqualTo(2);
    assertThat(pillar.views()).isEqualTo(300);
    assertThat(pillar.interactionRatePercent()).isEqualTo(6.7);
    assertThat(pillar.minimumSampleSize()).isEqualTo(2);
    assertThat(pillar.sampleSizeQualified()).isTrue();
    verify(snapshots)
        .findAllByObservedAtLessThanAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanOrderByObservedAtDesc(
            NOW, NOW.minusSeconds(86400), NOW);
  }

  @Test
  void keepsUnknownEvidenceVisibleButDoesNotQualifySmallCohort() {
    PublicationPerformanceSnapshot observation = snapshot(3L, "custom_claim", 50, 2);
    when(snapshots
            .findAllByObservedAtLessThanAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanOrderByObservedAtDesc(
                NOW, NOW.minusSeconds(86400), NOW))
        .thenReturn(List.of(observation));

    var report = service.report(NOW.minusSeconds(86400), NOW);

    assertThat(report.pillars())
        .singleElement()
        .satisfies(
            pillar -> {
              assertThat(pillar.pillarType()).isEqualTo("UNCLASSIFIED");
              assertThat(pillar.sampleSizeQualified()).isFalse();
            });
  }

  @Test
  void rejectsEmptyFutureAndOverlongRanges() {
    assertThatThrownBy(() -> service.report(NOW, NOW)).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(NOW, NOW.minusSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(94L * 86400), NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(NOW.minusSeconds(60), NOW.plusSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private PublicationPerformanceSnapshot snapshot(
      Long id, String claimKey, long views, long reactions) {
    Publication publication = mock(Publication.class);
    ContentDraft draft = mock(ContentDraft.class);
    ContentDraftEvidence evidence = mock(ContentDraftEvidence.class);
    PublicationPerformanceSnapshot snapshot = mock(PublicationPerformanceSnapshot.class);
    when(publication.getId()).thenReturn(id);
    when(publication.getStatus()).thenReturn(PublicationStatus.PUBLISHED);
    when(publication.getPublishedAt()).thenReturn(NOW.minusSeconds(3600));
    when(publication.getDraft()).thenReturn(draft);
    when(draft.getEvidence()).thenReturn(List.of(evidence));
    when(evidence.getClaimKey()).thenReturn(claimKey);
    when(snapshot.getPublication()).thenReturn(publication);
    when(snapshot.getViews()).thenReturn(views);
    when(snapshot.getReactions()).thenReturn(reactions);
    when(snapshot.getForwards()).thenReturn(0L);
    when(snapshot.getComments()).thenReturn(0L);
    return snapshot;
  }
}
