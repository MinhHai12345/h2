package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.domain.model.EditorialExperiment;
import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import com.h2football.module.publication.domain.model.EditorialExperimentVariant;
import com.h2football.module.publication.domain.repository.EditorialExperimentAssignmentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentVariantRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EditorialExperimentAllocationServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");
  private EditorialExperimentRepository experiments;
  private EditorialExperimentVariantRepository variants;
  private EditorialExperimentAssignmentRepository assignments;
  private ContentDraftRepository drafts;
  private EditorialExperimentAllocationService service;

  @BeforeEach
  void setUp() {
    experiments = mock(EditorialExperimentRepository.class);
    variants = mock(EditorialExperimentVariantRepository.class);
    assignments = mock(EditorialExperimentAssignmentRepository.class);
    drafts = mock(ContentDraftRepository.class);
    service =
        new EditorialExperimentAllocationService(
            experiments, variants, assignments, drafts, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void choosesLeastAssignedVariantAndPersistsAssignment() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    ContentDraft draft = mock(ContentDraft.class);
    EditorialExperimentVariant a = variant("A");
    EditorialExperimentVariant b = variant("B");
    EditorialExperimentAssignment saved = mock(EditorialExperimentAssignment.class);
    when(experiments.findByIdForUpdate(5L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus()).thenReturn(EditorialExperimentStatus.RUNNING);
    when(assignments.existsByExperimentIdAndDraftId(5L, 20L)).thenReturn(false);
    when(drafts.findById(20L)).thenReturn(Optional.of(draft));
    when(draft.getStatus()).thenReturn(ContentDraftStatus.APPROVED);
    when(draft.getId()).thenReturn(20L);
    when(variants.findAllByExperimentIdOrderByVariantKeyAsc(5L)).thenReturn(List.of(a, b));
    when(assignments.countByExperimentIdAndVariantKey(5L, "A")).thenReturn(4L);
    when(assignments.countByExperimentIdAndVariantKey(5L, "B")).thenReturn(2L);
    when(assignments.countByExperimentId(5L)).thenReturn(6L);
    when(assignments.save(any(EditorialExperimentAssignment.class))).thenReturn(saved);
    when(saved.getId()).thenReturn(88L);
    when(saved.getDraft()).thenReturn(draft);
    when(saved.getVariantKey()).thenReturn("B");
    when(saved.getAssignedAt()).thenReturn(NOW);

    var response = service.allocate(5L, new EditorialExperimentService.AllocateDraftRequest(20L));

    assertThat(response.variantKey()).isEqualTo("B");
    assertThat(response.assignmentId()).isEqualTo(88L);
    verify(assignments).countByExperimentId(5L);
    verify(experiments).findByIdForUpdate(5L);
  }

  @Test
  void rejectsDraftAlreadyAssigned() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    when(experiments.findByIdForUpdate(5L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus()).thenReturn(EditorialExperimentStatus.RUNNING);
    when(assignments.existsByExperimentIdAndDraftId(5L, 20L)).thenReturn(true);

    assertThatThrownBy(
            () -> service.allocate(5L, new EditorialExperimentService.AllocateDraftRequest(20L)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("already assigned");
  }

  @Test
  void rejectsNonApprovedDraft() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    ContentDraft draft = mock(ContentDraft.class);
    when(experiments.findByIdForUpdate(5L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus()).thenReturn(EditorialExperimentStatus.RUNNING);
    when(assignments.existsByExperimentIdAndDraftId(5L, 20L)).thenReturn(false);
    when(drafts.findById(20L)).thenReturn(Optional.of(draft));
    when(draft.getStatus()).thenReturn(ContentDraftStatus.NEEDS_REVIEW);

    assertThatThrownBy(
            () -> service.allocate(5L, new EditorialExperimentService.AllocateDraftRequest(20L)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("approved");
  }

  @Test
  void returnsExistingAssignmentForIdempotentRetry() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    EditorialExperimentAssignment previous = mock(EditorialExperimentAssignment.class);
    ContentDraft draft = mock(ContentDraft.class);
    when(experiments.findByIdForUpdate(5L)).thenReturn(Optional.of(experiment));
    when(assignments.findByExperimentIdAndRequestKey(5L, "retry-123"))
        .thenReturn(Optional.of(previous));
    when(previous.getDraft()).thenReturn(draft);
    when(draft.getId()).thenReturn(20L);
    when(previous.getId()).thenReturn(88L);
    when(previous.getVariantKey()).thenReturn("B");
    when(previous.getAssignedAt()).thenReturn(NOW);

    var response =
        service.allocate(5L, new EditorialExperimentService.AllocateDraftRequest(20L), "retry-123");

    assertThat(response.assignmentId()).isEqualTo(88L);
    assertThat(response.variantKey()).isEqualTo("B");
    verify(assignments, never()).save(any(EditorialExperimentAssignment.class));
  }

  @Test
  void rejectsReusingIdempotencyKeyForDifferentDraft() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    EditorialExperimentAssignment previous = mock(EditorialExperimentAssignment.class);
    ContentDraft previousDraft = mock(ContentDraft.class);
    when(experiments.findByIdForUpdate(5L)).thenReturn(Optional.of(experiment));
    when(assignments.findByExperimentIdAndRequestKey(5L, "retry-123"))
        .thenReturn(Optional.of(previous));
    when(previous.getDraft()).thenReturn(previousDraft);
    when(previousDraft.getId()).thenReturn(19L);

    assertThatThrownBy(
            () ->
                service.allocate(
                    5L, new EditorialExperimentService.AllocateDraftRequest(20L), "retry-123"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("different draft");
  }

  private EditorialExperimentVariant variant(String key) {
    EditorialExperimentVariant variant = mock(EditorialExperimentVariant.class);
    when(variant.getVariantKey()).thenReturn(key);
    return variant;
  }
}
