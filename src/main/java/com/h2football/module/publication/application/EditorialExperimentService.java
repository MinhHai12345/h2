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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EditorialExperimentService {
  private final EditorialExperimentRepository experiments;
  private final EditorialExperimentVariantRepository variants;
  private final EditorialExperimentAssignmentRepository assignments;
  private final ContentDraftRepository drafts;
  private final Clock clock;

  public EditorialExperimentService(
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
  public ExperimentResponse create(CreateExperimentRequest request) {
    if (request == null
        || request.variants() == null
        || request.variants().size() < 2
        || request.variants().size() > 5) {
      throw new IllegalArgumentException("An experiment must define between 2 and 5 variants");
    }
    Set<String> keys = new HashSet<>();
    for (VariantRequest variant : request.variants()) {
      if (variant == null
          || variant.variantKey() == null
          || !keys.add(variant.variantKey().trim().toLowerCase())) {
        throw new IllegalArgumentException("Variant keys must be unique and non-empty");
      }
    }
    EditorialExperiment experiment =
        experiments.save(
            new EditorialExperiment(
                request.title(),
                request.hypothesis(),
                request.channelId(),
                request.minimumSampleSize()));
    List<EditorialExperimentVariant> savedVariants =
        variants.saveAll(
            request.variants().stream()
                .map(
                    variant ->
                        new EditorialExperimentVariant(
                            experiment,
                            variant.variantKey(),
                            variant.name(),
                            variant.description()))
                .toList());
    return toResponse(experiment, savedVariants);
  }

  @Transactional
  public ExperimentResponse start(Long experimentId) {
    EditorialExperiment experiment = requireExperiment(experimentId);
    List<EditorialExperimentVariant> experimentVariants =
        variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId);
    experiment.start(Instant.now(clock), experimentVariants.size());
    return toResponse(experiments.save(experiment), experimentVariants);
  }

  @Transactional
  public AssignmentResponse assign(Long experimentId, AssignDraftRequest request) {
    EditorialExperiment experiment = requireExperiment(experimentId);
    if (experiment.getStatus() != EditorialExperimentStatus.RUNNING) {
      throw new IllegalStateException("Only running experiments accept assignments");
    }
    if (request == null || request.draftId() == null || request.draftId() <= 0) {
      throw new IllegalArgumentException("A positive draftId is required");
    }
    EditorialExperimentVariant variant =
        variants
            .findByExperimentIdAndVariantKey(experimentId, request.variantKey())
            .orElseThrow(
                () -> new IllegalArgumentException("Variant does not belong to this experiment"));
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
    EditorialExperimentAssignment assignment =
        assignments.save(
            new EditorialExperimentAssignment(
                experiment, draft, variant.getVariantKey(), Instant.now(clock)));
    return new AssignmentResponse(
        assignment.getId(),
        experimentId,
        draft.getId(),
        variant.getVariantKey(),
        assignment.getAssignedAt());
  }

  @Transactional
  public ExperimentResponse complete(Long experimentId) {
    EditorialExperiment experiment = requireExperiment(experimentId);
    experiment.complete(Instant.now(clock));
    return toResponse(
        experiments.save(experiment),
        variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId));
  }

  @Transactional(readOnly = true)
  public ExperimentResponse get(Long experimentId) {
    EditorialExperiment experiment = requireExperiment(experimentId);
    return toResponse(experiment, variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId));
  }

  @Transactional(readOnly = true)
  public List<ExperimentResponse> list() {
    return experiments.findAll().stream()
        .map(
            experiment ->
                toResponse(
                    experiment,
                    variants.findAllByExperimentIdOrderByVariantKeyAsc(experiment.getId())))
        .toList();
  }

  private EditorialExperiment requireExperiment(Long experimentId) {
    if (experimentId == null || experimentId <= 0) {
      throw new IllegalArgumentException("A positive experimentId is required");
    }
    return experiments
        .findById(experimentId)
        .orElseThrow(() -> new IllegalArgumentException("Editorial experiment does not exist"));
  }

  private ExperimentResponse toResponse(
      EditorialExperiment experiment, List<EditorialExperimentVariant> experimentVariants) {
    List<VariantSummary> summaries =
        experimentVariants.stream()
            .map(
                variant -> {
                  long assigned =
                      assignments.countByExperimentIdAndVariantKey(
                          experiment.getId(), variant.getVariantKey());
                  return new VariantSummary(
                      variant.getVariantKey(),
                      variant.getName(),
                      variant.getDescription(),
                      assigned,
                      assigned >= experiment.getMinimumSampleSize());
                })
            .toList();
    return new ExperimentResponse(
        experiment.getId(),
        experiment.getTitle(),
        experiment.getHypothesis(),
        experiment.getChannelId(),
        experiment.getMinimumSampleSize(),
        experiment.getStatus(),
        experiment.getStartedAt(),
        experiment.getCompletedAt(),
        summaries,
        "Số lượng được phân nhóm phản ánh mẫu đã gán, không đồng nghĩa nội dung đã xuất bản "
            + "hoặc có đủ dữ liệu hiệu suất.");
  }

  public record CreateExperimentRequest(
      String title,
      String hypothesis,
      String channelId,
      int minimumSampleSize,
      List<VariantRequest> variants) {}

  public record VariantRequest(String variantKey, String name, String description) {}

  public record AssignDraftRequest(Long draftId, String variantKey) {}

  public record AllocateDraftRequest(Long draftId) {}

  public record AssignmentResponse(
      Long assignmentId, Long experimentId, Long draftId, String variantKey, Instant assignedAt) {}

  public record VariantSummary(
      String variantKey,
      String name,
      String description,
      long assignedDraftCount,
      boolean sampleSizeReached) {}

  public record ExperimentResponse(
      Long experimentId,
      String title,
      String hypothesis,
      String channelId,
      int minimumSampleSize,
      EditorialExperimentStatus status,
      Instant startedAt,
      Instant completedAt,
      List<VariantSummary> variants,
      String interpretationNote) {
    public ExperimentResponse {
      variants = List.copyOf(variants);
    }
  }
}
