package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.domain.model.EditorialExperiment;
import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EditorialExperimentServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-08T00:00:00Z");

  @Mock private EditorialExperimentRepository experiments;
  @Mock private EditorialExperimentVariantRepository variants;
  @Mock private EditorialExperimentAssignmentRepository assignments;
  @Mock private ContentDraftRepository drafts;

  private EditorialExperimentService service;

  @BeforeEach
  void setUp() {
    service =
        new EditorialExperimentService(
            experiments, variants, assignments, drafts, Clock.fixed(NOW, ZoneOffset.UTC));
  }

  @Test
  void rejectsExperimentWithoutAtLeastTwoVariants() {
    var request =
        new EditorialExperimentService.CreateExperimentRequest(
            "Headline study",
            "A concise headline improves reading",
            "telegram-main",
            5,
            List.of(new EditorialExperimentService.VariantRequest("A", "Control", null)));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("between 2 and 5");
  }

  @Test
  void rejectsDuplicateVariantKeysIgnoringCase() {
    var request =
        new EditorialExperimentService.CreateExperimentRequest(
            "Headline study",
            "A concise headline improves reading",
            "telegram-main",
            5,
            List.of(
                new EditorialExperimentService.VariantRequest("A", "Control", null),
                new EditorialExperimentService.VariantRequest("a", "Alternative", null)));

    assertThatThrownBy(() -> service.create(request))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("unique");
  }

  @Test
  void assignsOnlyApprovedDraftsToVariantsOfRunningExperiment() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    EditorialExperimentVariant variant = mock(EditorialExperimentVariant.class);
    ContentDraft draft = mock(ContentDraft.class);
    EditorialExperimentAssignment assignment = mock(EditorialExperimentAssignment.class);
    when(experiments.findById(21L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus())
        .thenReturn(
            com.h2football.module.publication.domain.model.EditorialExperimentStatus.RUNNING);
    when(variants.findByExperimentIdAndVariantKey(21L, "A")).thenReturn(Optional.of(variant));
    when(variant.getVariantKey()).thenReturn("A");
    when(assignments.existsByExperimentIdAndDraftId(21L, 91L)).thenReturn(false);
    when(drafts.findById(91L)).thenReturn(Optional.of(draft));
    when(draft.getStatus()).thenReturn(ContentDraftStatus.APPROVED);
    when(draft.getId()).thenReturn(91L);
    when(assignments.save(any(EditorialExperimentAssignment.class))).thenReturn(assignment);
    when(assignment.getId()).thenReturn(101L);
    when(assignment.getAssignedAt()).thenReturn(NOW);

    var response = service.assign(21L, new EditorialExperimentService.AssignDraftRequest(91L, "A"));

    assertThat(response.assignmentId()).isEqualTo(101L);
    assertThat(response.experimentId()).isEqualTo(21L);
    assertThat(response.draftId()).isEqualTo(91L);
    assertThat(response.variantKey()).isEqualTo("A");
    assertThat(response.assignedAt()).isEqualTo(NOW);
  }

  @Test
  void refusesToAssignDraftMoreThanOnce() {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    when(experiments.findById(21L)).thenReturn(Optional.of(experiment));
    when(experiment.getStatus())
        .thenReturn(
            com.h2football.module.publication.domain.model.EditorialExperimentStatus.RUNNING);
    when(variants.findByExperimentIdAndVariantKey(21L, "A"))
        .thenReturn(Optional.of(mock(EditorialExperimentVariant.class)));
    when(assignments.existsByExperimentIdAndDraftId(21L, 91L)).thenReturn(true);

    assertThatThrownBy(
            () -> service.assign(21L, new EditorialExperimentService.AssignDraftRequest(91L, "A")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("already assigned");
  }
}
