package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.EditorialExperiment;
import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import com.h2football.module.publication.domain.model.EditorialExperimentVariant;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.EditorialExperimentAssignmentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentVariantRepository;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EditorialExperimentPerformanceServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");
  private static final Instant STARTED = NOW.minusSeconds(7 * 86400L);

  @Mock private EditorialExperimentRepository experiments;
  @Mock private EditorialExperimentVariantRepository variants;
  @Mock private EditorialExperimentAssignmentRepository assignments;
  @Mock private PublicationRepository publications;
  @Mock private PublicationPerformanceSnapshotRepository snapshots;

  private EditorialExperimentPerformanceService service;

  @BeforeEach
  void setUp() {
    service =
        new EditorialExperimentPerformanceService(
            experiments,
            variants,
            assignments,
            publications,
            snapshots,
            Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void measuresOnlyPublishedDraftsWithSnapshotsInComparableObservationWindow() {
    EditorialExperiment experiment = experiment();
    ContentDraft draftA1 = draft(11L);
    ContentDraft draftA2 = draft(12L);
    ContentDraft draftB1 = draft(13L);
    ContentDraft draftB2 = draft(14L);
    EditorialExperimentAssignment assignmentA1 = assignment(draftA1, "A");
    EditorialExperimentAssignment assignmentA2 = assignment(draftA2, "A");
    EditorialExperimentAssignment assignmentB1 = assignment(draftB1, "B");
    EditorialExperimentAssignment assignmentB2 = assignment(draftB2, "B");
    Publication publicationA1 = publication(101L, draftA1, NOW.minusSeconds(48 * 3600L));
    Publication publicationA2 = publication(102L, draftA2, NOW.minusSeconds(48 * 3600L));
    Publication publicationB1 = publication(103L, draftB1, NOW.minusSeconds(48 * 3600L));
    Publication publicationB2 = publication(104L, draftB2, NOW.minusSeconds(48 * 3600L));
    PublicationPerformanceSnapshot snapshotA1 = snapshot(publicationA1, 100, 20);
    PublicationPerformanceSnapshot snapshotA2 = snapshot(publicationA2, 100, 20);
    PublicationPerformanceSnapshot snapshotB1 = snapshot(publicationB1, 200, 10);
    PublicationPerformanceSnapshot snapshotB2 = snapshot(publicationB2, 200, 10);

    when(experiments.findById(7L)).thenReturn(Optional.of(experiment));
    List<EditorialExperimentVariant> experimentVariants = List.of(variant("A"), variant("B"));
    when(variants.findAllByExperimentIdOrderByVariantKeyAsc(7L)).thenReturn(experimentVariants);
    when(assignments.findAllByExperimentIdOrderByAssignedAtAsc(7L))
        .thenReturn(List.of(assignmentA1, assignmentA2, assignmentB1, assignmentB2));
    when(publications.findAllByDraftIdInAndChannelIdAndStatus(
            List.of(11L, 12L, 13L, 14L), "telegram-main", PublicationStatus.PUBLISHED))
        .thenReturn(List.of(publicationA1, publicationA2, publicationB1, publicationB2));
    when(snapshots.findAllByPublicationIdInAndObservedAtBetweenOrderByObservedAtAsc(
            List.of(101L, 102L, 103L, 104L), STARTED.plusSeconds(86400), NOW))
        .thenReturn(List.of(snapshotA1, snapshotA2, snapshotB1, snapshotB2));

    var report = service.report(7L);

    assertThat(report.comparisonEligible()).isTrue();
    assertThat(report.variants()).hasSize(2);
    assertThat(report.variants())
        .filteredOn(v -> v.variantKey().equals("A"))
        .singleElement()
        .satisfies(
            v -> {
              assertThat(v.assignedDraftCount()).isEqualTo(2);
              assertThat(v.publishedCount()).isEqualTo(2);
              assertThat(v.observedPublicationCount()).isEqualTo(2);
              assertThat(v.interactionRatePercent()).isEqualTo(20.0);
              assertThat(v.sampleSizeQualified()).isTrue();
            });
    assertThat(report.interpretationNote()).contains("sai lệch lựa chọn");
  }

  @Test
  void doesNotQualifyVariantWithoutMatureObservation() {
    EditorialExperiment experiment = experiment();
    ContentDraft draft = draft(11L);
    EditorialExperimentAssignment assignment = assignment(draft, "A");
    Publication publication = mock(Publication.class);
    when(publication.getId()).thenReturn(101L);
    when(publication.getDraft()).thenReturn(draft);
    when(experiments.findById(7L)).thenReturn(Optional.of(experiment));
    List<EditorialExperimentVariant> experimentVariants = List.of(variant("A"), variant("B"));
    when(variants.findAllByExperimentIdOrderByVariantKeyAsc(7L)).thenReturn(experimentVariants);
    when(assignments.findAllByExperimentIdOrderByAssignedAtAsc(7L)).thenReturn(List.of(assignment));
    when(publications.findAllByDraftIdInAndChannelIdAndStatus(
            List.of(11L), "telegram-main", PublicationStatus.PUBLISHED))
        .thenReturn(List.of(publication));
    when(snapshots.findAllByPublicationIdInAndObservedAtBetweenOrderByObservedAtAsc(
            List.of(101L), STARTED.plusSeconds(86400), NOW))
        .thenReturn(List.of());

    var report = service.report(7L);

    assertThat(report.comparisonEligible()).isFalse();
    assertThat(report.variants())
        .filteredOn(v -> v.variantKey().equals("A"))
        .singleElement()
        .satisfies(
            v -> {
              assertThat(v.publishedCount()).isEqualTo(1);
              assertThat(v.observedPublicationCount()).isZero();
              assertThat(v.sampleSizeQualified()).isFalse();
            });
  }

  @Test
  void rejectsDraftExperimentBeforeItStarts() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    when(experiments.findById(7L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus()).thenReturn(EditorialExperimentStatus.DRAFT);

    assertThatThrownBy(() -> service.report(7L))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Start the experiment");
  }

  private EditorialExperiment experiment() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    when(experiment.getStatus()).thenReturn(EditorialExperimentStatus.COMPLETED);
    when(experiment.getStartedAt()).thenReturn(STARTED);
    when(experiment.getChannelId()).thenReturn("telegram-main");
    when(experiment.getMinimumSampleSize()).thenReturn(2);
    return experiment;
  }

  private EditorialExperimentVariant variant(String key) {
    EditorialExperimentVariant variant = mock(EditorialExperimentVariant.class);
    when(variant.getVariantKey()).thenReturn(key);
    return variant;
  }

  private ContentDraft draft(Long id) {
    ContentDraft draft = mock(ContentDraft.class);
    when(draft.getId()).thenReturn(id);
    return draft;
  }

  private EditorialExperimentAssignment assignment(ContentDraft draft, String key) {
    EditorialExperimentAssignment assignment = mock(EditorialExperimentAssignment.class);
    when(assignment.getDraft()).thenReturn(draft);
    when(assignment.getVariantKey()).thenReturn(key);
    return assignment;
  }

  private Publication publication(Long id, ContentDraft draft, Instant publishedAt) {
    Publication publication = mock(Publication.class);
    when(publication.getId()).thenReturn(id);
    when(publication.getDraft()).thenReturn(draft);
    when(publication.getPublishedAt()).thenReturn(publishedAt);
    return publication;
  }

  private PublicationPerformanceSnapshot snapshot(
      Publication publication, long views, long reactions) {
    PublicationPerformanceSnapshot snapshot = mock(PublicationPerformanceSnapshot.class);
    when(snapshot.getPublication()).thenReturn(publication);
    Instant observedAt = publication.getPublishedAt().plusSeconds(36 * 3600L);
    when(snapshot.getObservedAt()).thenReturn(observedAt);
    when(snapshot.getViews()).thenReturn(views);
    when(snapshot.getReactions()).thenReturn(reactions);
    when(snapshot.getForwards()).thenReturn(0L);
    when(snapshot.getComments()).thenReturn(0L);
    return snapshot;
  }
}
