package com.h2football.module.publication.application;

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
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EditorialExperimentAllocationService {
  private final EditorialExperimentRepository experiments;
  private final EditorialExperimentVariantRepository variants;
  private final EditorialExperimentAssignmentRepository assignments;
  private final ContentDraftRepository drafts;
  private final Clock clock;

  public EditorialExperimentAllocationService(
      EditorialExperimentRepository experiments,
      EditorialExperimentVariantRepository variants,
      EditorialExperimentAssignmentRepository assignments,
      ContentDraftRepository drafts,
      Clock clock) {
    this.experiments = experiments;
    this.variants = variants;
    this.assignments = assignments;
    this.drafts = drafts;
    this.clock = clock;
  }

  @Transactional
  public EditorialExperimentService.AssignmentResponse allocate(
      Long experimentId, EditorialExperimentService.AllocateDraftRequest request) {
    if (experimentId == null || experimentId <= 0 || request == null
        || request.draftId() == null || request.draftId() <= 0) {
      throw new IllegalArgumentException("Positive experimentId and draftId are required");
    }

    EditorialExperiment experiment = experiments.findByIdForUpdate(experimentId)
        .orElseThrow(() -> new IllegalArgumentException("Editorial experiment does not exist"));
    if (experiment.getStatus() != EditorialExperimentStatus.RUNNING) {
      throw new IllegalStateException("Only running experiments accept allocations");
    }
    if (assignments.existsByExperimentIdAndDraftId(experimentId, request.draftId())) {
      throw new IllegalStateException("Draft is already assigned in this experiment");
    }
    ContentDraft draft = drafts.findById(request.draftId())
        .orElseThrow(() -> new IllegalArgumentException("Content draft does not exist"));
    if (draft.getStatus() != ContentDraftStatus.APPROVED) {
      throw new IllegalStateException("Only approved content drafts can enter an experiment");
    }

    List<EditorialExperimentVariant> available = variants
        .findAllByExperimentIdOrderByVariantKeyAsc(experimentId);
    if (available.size() < 2) {
      throw new IllegalStateException("At least two experiment variants are required");
    }
    long minimum = available.stream()
        .mapToLong(variant -> assignments.countByExperimentIdAndVariantKey(
            experimentId, variant.getVariantKey()))
        .min()
        .orElseThrow();
    List<EditorialExperimentVariant> leastAssigned = available.stream()
        .filter(variant -> assignments.countByExperimentIdAndVariantKey(
            experimentId, variant.getVariantKey()) == minimum)
        .toList();

    int tieBreakIndex = Math.floorMod(
        Long.hashCode(experimentId * 31L + request.draftId()), leastAssigned.size());
    EditorialExperimentVariant selected = leastAssigned.get(tieBreakIndex);
    EditorialExperimentAssignment assignment = assignments.save(
        new EditorialExperimentAssignment(
            experiment, draft, selected.getVariantKey(), Instant.now(clock)));

    return new EditorialExperimentService.AssignmentResponse(
        assignment.getId(), experimentId, draft.getId(), selected.getVariantKey(),
        assignment.getAssignedAt());
  }
}
