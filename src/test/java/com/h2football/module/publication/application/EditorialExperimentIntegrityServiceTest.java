package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.EditorialExperiment;
import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import com.h2football.module.publication.domain.model.EditorialExperimentVariant;
import com.h2football.module.publication.domain.repository.EditorialExperimentAssignmentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentVariantRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class EditorialExperimentIntegrityServiceTest {
  @Mock private EditorialExperimentRepository experiments;
  @Mock private EditorialExperimentVariantRepository variants;
  @Mock private EditorialExperimentAssignmentRepository assignments;
  @Mock private EditorialExperimentPerformanceService performance;

  private EditorialExperimentIntegrityService service;

  @BeforeEach
  void setUp() {
    service = new EditorialExperimentIntegrityService(experiments, variants, assignments, performance);
  }

  @Test
  void reportsBalancedAssignmentsAndAuditCoverageForDraftExperiment() {
    EditorialExperiment experiment = experiment(EditorialExperimentStatus.DRAFT);
    when(experiments.findById(9L)).thenReturn(Optional.of(experiment));
    List<EditorialExperimentVariant> experimentVariants = List.of(variant("A"), variant("B"));
    List<EditorialExperimentAssignment> experimentAssignments =
        List.of(assignment("A", true, "key-1"), assignment("B", false, null));
    when(variants.findAllByExperimentIdOrderByVariantKeyAsc(9L))
        .thenReturn(experimentVariants);
    when(assignments.findAllByExperimentIdOrderByAssignedAtAsc(9L))
        .thenReturn(experimentAssignments);

    var report = service.report(9L);

    assertThat(report.assignmentCount()).isEqualTo(2);
    assertThat(report.auditedAssignmentCount()).isEqualTo(1);
    assertThat(report.assignmentMissingAuditMetadataCount()).isEqualTo(1);
    assertThat(report.idempotencyKeyCount()).isEqualTo(1);
    assertThat(report.auditCoveragePercent()).isEqualTo(50.0);
    assertThat(report.assignmentImbalance()).isZero();
    assertThat(report.assignmentIntegrityPassed()).isTrue();
    assertThat(report.statisticalDataReady()).isFalse();
    assertThat(report.variants()).extracting(
        EditorialExperimentIntegrityService.VariantIntegrity::assignedDraftCount)
        .containsExactly(1L, 1L);
  }

  @Test
  void surfacesUnknownVariantAndImbalance() {
    EditorialExperiment experiment = experiment(EditorialExperimentStatus.DRAFT);
    when(experiments.findById(9L)).thenReturn(Optional.of(experiment));
    List<EditorialExperimentVariant> experimentVariants = List.of(variant("A"), variant("B"));
    List<EditorialExperimentAssignment> experimentAssignments = List.of(
        assignment("A", true, null),
        assignment("A", true, null),
        assignment("UNKNOWN", true, null));
    when(variants.findAllByExperimentIdOrderByVariantKeyAsc(9L))
        .thenReturn(experimentVariants);
    when(assignments.findAllByExperimentIdOrderByAssignedAtAsc(9L))
        .thenReturn(experimentAssignments);

    var report = service.report(9L);

    assertThat(report.assignmentImbalance()).isEqualTo(2);
    assertThat(report.unknownVariantAssignmentCount()).isEqualTo(1);
    assertThat(report.assignmentIntegrityPassed()).isFalse();
    assertThat(report.findings()).anyMatch(value -> value.contains("biến thể không còn tồn tại"));
  }

  @Test
  void rejectsUnknownExperiment() {
    when(experiments.findById(9L)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.report(9L))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not exist");
  }

  private EditorialExperiment experiment(EditorialExperimentStatus status) {
    EditorialExperiment experiment = mock(EditorialExperiment.class);
    when(experiment.getId()).thenReturn(9L);
    when(experiment.getTitle()).thenReturn("Headline experiment");
    when(experiment.getChannelId()).thenReturn("telegram-main");
    when(experiment.getStatus()).thenReturn(status);
    when(experiment.getMinimumSampleSize()).thenReturn(2);
    return experiment;
  }

  private EditorialExperimentVariant variant(String key) {
    EditorialExperimentVariant variant = mock(EditorialExperimentVariant.class);
    when(variant.getVariantKey()).thenReturn(key);
    when(variant.getName()).thenReturn("Variant " + key);
    return variant;
  }

  private EditorialExperimentAssignment assignment(String key, boolean audited, String requestKey) {
    EditorialExperimentAssignment assignment = mock(EditorialExperimentAssignment.class);
    when(assignment.getVariantKey()).thenReturn(key);
    when(assignment.getAllocationSequence()).thenReturn(audited ? 1L : null);
    when(assignment.getAllocationAlgorithmVersion()).thenReturn(audited ? "BALANCED_LEAST_ASSIGNED_V1" : null);
    when(assignment.getAllocationCountsBefore()).thenReturn(audited ? "{A:0,B:0}" : null);
    when(assignment.getRequestKey()).thenReturn(requestKey);
    return assignment;
  }
}
