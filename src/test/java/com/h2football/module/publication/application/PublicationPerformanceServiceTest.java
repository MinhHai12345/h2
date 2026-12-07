package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationPerformanceSource;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PublicationPerformanceServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T12:00:00Z");
  private PublicationStateService publications;
  private PublicationPerformanceSnapshotRepository snapshots;
  private PublicationPerformanceService service;

  @BeforeEach
  void setUp() {
    publications = mock(PublicationStateService.class);
    snapshots = mock(PublicationPerformanceSnapshotRepository.class);
    service = new PublicationPerformanceService(
        publications, snapshots, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void recordsMetricsOnlyForConfirmedPublishedContent() {
    Publication publication = publishedPublication();
    when(publications.get(12L)).thenReturn(publication);
    when(snapshots.findByPublicationIdAndObservedAtAndSource(
        12L, NOW.minusSeconds(60), PublicationPerformanceSource.TELEGRAM_ADMIN_SNAPSHOT))
        .thenReturn(Optional.empty());
    when(snapshots.save(org.mockito.ArgumentMatchers.any(PublicationPerformanceSnapshot.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    var result = service.record(12L, NOW.minusSeconds(60), 1000, 40, 10, 5,
        PublicationPerformanceSource.TELEGRAM_ADMIN_SNAPSHOT);

    assertThat(result.getViews()).isEqualTo(1000);
    assertThat(result.getReactions()).isEqualTo(40);
  }

  @Test
  void rejectsNegativeMetricsAndUnpublishedRecords() {
    assertThatThrownBy(() -> service.record(12L, NOW.minusSeconds(60), -1, 0, 0, 0,
        PublicationPerformanceSource.MANUAL_REVIEW)).isInstanceOf(IllegalArgumentException.class);

    Publication publication = mock(Publication.class);
    when(publications.get(12L)).thenReturn(publication);
    when(publication.getStatus()).thenReturn(PublicationStatus.PENDING);
    assertThatThrownBy(() -> service.record(12L, NOW.minusSeconds(60), 1, 0, 0, 0,
        PublicationPerformanceSource.MANUAL_REVIEW)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void aggregatesLatestObservationPerPublicationByModelAndTemplateVersion() {
    Publication first = publishedPublication(12L);
    Publication second = publishedPublication(13L);
    ContentDraft firstDraft = mock(ContentDraft.class);
    ContentDraft secondDraft = mock(ContentDraft.class);
    when(first.getDraft()).thenReturn(firstDraft);
    when(second.getDraft()).thenReturn(secondDraft);
    when(firstDraft.getModelVersion()).thenReturn("model-v1");
    when(firstDraft.getTemplateVersion()).thenReturn("template-v1");
    when(secondDraft.getModelVersion()).thenReturn("model-v1");
    when(secondDraft.getTemplateVersion()).thenReturn("template-v1");

    PublicationPerformanceSnapshot firstLatest = new PublicationPerformanceSnapshot(
        first, NOW.minusSeconds(30), 1000, 50, 10, 5,
        PublicationPerformanceSource.TELEGRAM_ADMIN_SNAPSHOT);
    PublicationPerformanceSnapshot secondLatest = new PublicationPerformanceSnapshot(
        second, NOW.minusSeconds(20), 500, 20, 5, 0,
        PublicationPerformanceSource.TELEGRAM_ADMIN_SNAPSHOT);
    when(snapshots.findAllByObservedAtLessThanEqualOrderByObservedAtDesc(NOW))
        .thenReturn(List.of(firstLatest, secondLatest));

    var report = service.report(NOW.minusSeconds(3600), NOW);

    assertThat(report.versions()).hasSize(1);
    assertThat(report.versions().get(0).publicationCount()).isEqualTo(2);
    assertThat(report.versions().getFirst().views()).isEqualTo(1500);
    assertThat(report.versions().getFirst().interactionRatePercent()).isEqualTo(6.0);
  }

  private Publication publishedPublication(Long publicationId) {
    Publication publication = mock(Publication.class);
    when(publication.getStatus()).thenReturn(PublicationStatus.PUBLISHED);
    when(publication.getTelegramMessageId()).thenReturn(55L);
    when(publication.getPublishedAt()).thenReturn(NOW.minusSeconds(7200));
    when(publication.getId()).thenReturn(publicationId);
    return publication;
  }
}
