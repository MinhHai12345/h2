package com.h2football.module.publication.application;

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
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EditorialExperimentPerformanceService {
  private static final Duration MINIMUM_OBSERVATION_AGE = Duration.ofHours(24);
  private static final Duration MAXIMUM_OBSERVATION_AGE = Duration.ofHours(72);

  private final EditorialExperimentRepository experiments;
  private final EditorialExperimentVariantRepository variants;
  private final EditorialExperimentAssignmentRepository assignments;
  private final PublicationRepository publications;
  private final PublicationPerformanceSnapshotRepository snapshots;
  private final Clock clock;

  public EditorialExperimentPerformanceService(
      EditorialExperimentRepository experiments,
      EditorialExperimentVariantRepository variants,
      EditorialExperimentAssignmentRepository assignments,
      PublicationRepository publications,
      PublicationPerformanceSnapshotRepository snapshots,
      Clock clock) {
    this.experiments = experiments;
    this.variants = variants;
    this.assignments = assignments;
    this.publications = publications;
    this.snapshots = snapshots;
    this.clock = clock;
  }

  public ExperimentPerformanceReport report(Long experimentId) {
    if (experimentId == null || experimentId <= 0) {
      throw new IllegalArgumentException("A positive experimentId is required");
    }
    EditorialExperiment experiment =
        experiments
            .findById(experimentId)
            .orElseThrow(() -> new IllegalArgumentException("Editorial experiment does not exist"));
    if (experiment.getStatus() == EditorialExperimentStatus.DRAFT) {
      throw new IllegalStateException("Start the experiment before requesting performance results");
    }

    List<EditorialExperimentVariant> experimentVariants =
        variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId);
    List<EditorialExperimentAssignment> experimentAssignments =
        assignments.findAllByExperimentIdOrderByAssignedAtAsc(experimentId);
    List<Long> draftIds =
        experimentAssignments.stream()
            .map(assignment -> assignment.getDraft().getId())
            .distinct()
            .toList();

    Map<Long, Publication> publicationByDraft = new HashMap<>();
    if (!draftIds.isEmpty()) {
      publications
          .findAllByDraftIdInAndChannelIdAndStatus(
              draftIds, experiment.getChannelId(), PublicationStatus.PUBLISHED)
          .forEach(
              publication -> publicationByDraft.put(publication.getDraft().getId(), publication));
    }

    Instant now = Instant.now(clock);
    Instant observationFrom = experiment.getStartedAt().plus(MINIMUM_OBSERVATION_AGE);
    List<PublicationPerformanceSnapshot> observations =
        publicationByDraft.isEmpty()
            ? List.of()
            : snapshots.findAllByPublicationIdInAndObservedAtBetweenOrderByObservedAtAsc(
                publicationByDraft.values().stream().map(Publication::getId).toList(),
                observationFrom,
                now);

    Map<Long, PublicationPerformanceSnapshot> eligibleSnapshots = new HashMap<>();
    for (PublicationPerformanceSnapshot snapshot : observations) {
      Publication publication = snapshot.getPublication();
      Instant publishedAt = publication.getPublishedAt();
      if (publishedAt == null) {
        continue;
      }
      Instant eligibleFrom = publishedAt.plus(MINIMUM_OBSERVATION_AGE);
      Instant eligibleUntil = publishedAt.plus(MAXIMUM_OBSERVATION_AGE);
      if (!snapshot.getObservedAt().isBefore(eligibleFrom)
          && !snapshot.getObservedAt().isAfter(eligibleUntil)) {
        eligibleSnapshots.putIfAbsent(publication.getId(), snapshot);
      }
    }

    Map<String, Aggregate> aggregateByVariant = new LinkedHashMap<>();
    experimentVariants.forEach(
        variant -> aggregateByVariant.put(variant.getVariantKey(), new Aggregate()));
    for (EditorialExperimentAssignment assignment : experimentAssignments) {
      Aggregate aggregate = aggregateByVariant.get(assignment.getVariantKey());
      if (aggregate == null) {
        continue;
      }
      aggregate.assigned++;
      Publication publication = publicationByDraft.get(assignment.getDraft().getId());
      if (publication == null) {
        continue;
      }
      aggregate.published++;
      PublicationPerformanceSnapshot snapshot = eligibleSnapshots.get(publication.getId());
      if (snapshot != null) {
        aggregate.add(snapshot);
      }
    }

    List<VariantPerformance> results = new ArrayList<>();
    aggregateByVariant.forEach(
        (key, aggregate) -> {
          boolean qualified = aggregate.observed >= experiment.getMinimumSampleSize();
          results.add(aggregate.toResult(key, experiment.getMinimumSampleSize(), qualified));
        });
    results.sort(Comparator.comparing(VariantPerformance::variantKey));

    long qualifiedVariants =
        results.stream().filter(VariantPerformance::sampleSizeQualified).count();
    return new ExperimentPerformanceReport(
        experimentId,
        experiment.getTitle(),
        experiment.getChannelId(),
        experiment.getStatus(),
        experiment.getStartedAt(),
        experiment.getCompletedAt(),
        experiment.getMinimumSampleSize(),
        MINIMUM_OBSERVATION_AGE.toHours(),
        MAXIMUM_OBSERVATION_AGE.toHours(),
        results,
        qualifiedVariants >= 2,
        "Chỉ số sử dụng snapshot đầu tiên trong cửa sổ 24–72 giờ sau khi xuất bản. "
            + "Mỗi biến thể cần đủ số publication có snapshot hợp lệ. Kết quả là mô tả "
            + "quan sát, không chứng minh quan hệ nhân quả; phân nhóm không được ngẫu nhiên hóa "
            + "tự động nên có thể tồn tại sai lệch lựa chọn.");
  }

  private static final class Aggregate {
    private long assigned;
    private long published;
    private long observed;
    private long views;
    private long reactions;
    private long forwards;
    private long comments;

    private void add(PublicationPerformanceSnapshot snapshot) {
      observed++;
      views = Math.addExact(views, snapshot.getViews());
      reactions = Math.addExact(reactions, snapshot.getReactions());
      forwards = Math.addExact(forwards, snapshot.getForwards());
      comments = Math.addExact(comments, snapshot.getComments());
    }

    private VariantPerformance toResult(String key, int minimum, boolean qualified) {
      long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
      double rate = views == 0 ? 0.0 : Math.round(interactions * 1000.0 / views) / 10.0;
      return new VariantPerformance(
          key, assigned, published, observed, views, reactions, forwards, comments, rate, minimum,
          qualified);
    }
  }

  public record VariantPerformance(
      String variantKey,
      long assignedDraftCount,
      long publishedCount,
      long observedPublicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified) {}

  public record ExperimentPerformanceReport(
      Long experimentId,
      String title,
      String channelId,
      EditorialExperimentStatus status,
      Instant startedAt,
      Instant completedAt,
      int minimumSampleSize,
      long minimumObservationAgeHours,
      long maximumObservationAgeHours,
      List<VariantPerformance> variants,
      boolean comparisonEligible,
      String interpretationNote) {
    public ExperimentPerformanceReport {
      variants = List.copyOf(variants);
    }
  }
}
