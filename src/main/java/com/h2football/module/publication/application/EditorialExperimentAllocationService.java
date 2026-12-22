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
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EditorialExperimentAllocationService {
  private static final String ALGORITHM_VERSION = "BALANCED_LEAST_ASSIGNED_V1";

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
    return allocate(experimentId, request, null);
  }

  @Transactional
  public EditorialExperimentService.AssignmentResponse allocate(
      Long experimentId,
      EditorialExperimentService.AllocateDraftRequest request,
      String requestKey) {
    if (experimentId == null
        || experimentId <= 0
        || request == null
        || request.draftId() == null
        || request.draftId() <= 0) {
      throw new IllegalArgumentException("Positive experimentId and draftId are required");
    }
    if (requestKey != null && (requestKey.isBlank() || requestKey.trim().length() > 100)) {
      throw new IllegalArgumentException("requestKey must contain between 1 and 100 characters");
    }

    EditorialExperiment experiment =
        experiments
            .findByIdForUpdate(experimentId)
            .orElseThrow(() -> new IllegalArgumentException("Editorial experiment does not exist"));

    if (requestKey != null) {
      var existing = assignments.findByExperimentIdAndRequestKey(experimentId, requestKey.trim());
      if (existing.isPresent()) {
        EditorialExperimentAssignment previous = existing.get();
        if (!previous.getDraft().getId().equals(request.draftId())) {
          throw new IllegalStateException("Request key was already used for a different draft");
        }
        return response(previous, experimentId);
      }
    }

    if (experiment.getStatus() != EditorialExperimentStatus.RUNNING) {
      throw new IllegalStateException("Only running experiments accept allocations");
    }
    if (assignments.existsByExperimentIdAndDraftId(experimentId, request.draftId())) {
      throw new IllegalStateException("Draft is already assigned in this experiment");
    }
    ContentDraft draft =
        drafts
            .findById(request.draftId())
            .orElseThrow(() -> new IllegalArgumentException("Content draft does not exist"));
    if (draft.getStatus() != ContentDraftStatus.APPROVED) {
      throw new IllegalStateException("Only approved content drafts can enter an experiment");
    }

    List<EditorialExperimentVariant> available =
        variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId);
    if (available.size() < 2) {
      throw new IllegalStateException("At least two experiment variants are required");
    }
    List<VariantCount> counts =
        available.stream()
            .map(
                variant ->
                    new VariantCount(
                        variant.getVariantKey(),
                        assignments.countByExperimentIdAndVariantKey(
                            experimentId, variant.getVariantKey())))
            .toList();
    long minimum = counts.stream().mapToLong(VariantCount::assignedCount).min().orElseThrow();
    List<VariantCount> leastAssigned =
        counts.stream().filter(count -> count.assignedCount() == minimum).toList();

    int tieBreakIndex =
        Math.floorMod(Long.hashCode(experimentId * 31L + request.draftId()), leastAssigned.size());
    String selectedKey = leastAssigned.get(tieBreakIndex).variantKey();
    long sequence = assignments.countByExperimentId(experimentId) + 1;
    String snapshot =
        counts.stream()
            .map(count -> count.variantKey() + ":" + count.assignedCount())
            .collect(Collectors.joining(",", "{", "}"));

    EditorialExperimentAssignment assignment =
        assignments.save(
            new EditorialExperimentAssignment(
                experiment,
                draft,
                selectedKey,
                Instant.now(clock),
                requestKey,
                sequence,
                ALGORITHM_VERSION,
                snapshot));

    return response(assignment, experimentId);
  }

  private EditorialExperimentService.AssignmentResponse response(
      EditorialExperimentAssignment assignment, Long experimentId) {
    return new EditorialExperimentService.AssignmentResponse(
        assignment.getId(),
        experimentId,
        assignment.getDraft().getId(),
        assignment.getVariantKey(),
        assignment.getAssignedAt());
  }

  public record VariantCount(String variantKey, long assignedCount) {}
}
