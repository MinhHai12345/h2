package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.EditorialExperiment;
import com.h2football.module.publication.domain.model.EditorialExperimentAssignment;
import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import com.h2football.module.publication.domain.model.EditorialExperimentVariant;
import com.h2football.module.publication.domain.repository.EditorialExperimentAssignmentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentRepository;
import com.h2football.module.publication.domain.repository.EditorialExperimentVariantRepository;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EditorialExperimentIntegrityService {
  private final EditorialExperimentRepository experiments;
  private final EditorialExperimentVariantRepository variants;
  private final EditorialExperimentAssignmentRepository assignments;
  private final EditorialExperimentPerformanceService performance;

  public EditorialExperimentIntegrityService(
      EditorialExperimentRepository experiments,
      EditorialExperimentVariantRepository variants,
      EditorialExperimentAssignmentRepository assignments,
      EditorialExperimentPerformanceService performance) {
    this.experiments = experiments;
    this.variants = variants;
    this.assignments = assignments;
    this.performance = performance;
  }

  public ExperimentIntegrityReport report(Long experimentId) {
    if (experimentId == null || experimentId <= 0) {
      throw new IllegalArgumentException("A positive experimentId is required");
    }
    EditorialExperiment experiment =
        experiments
            .findById(experimentId)
            .orElseThrow(() -> new IllegalArgumentException("Editorial experiment does not exist"));

    List<EditorialExperimentVariant> experimentVariants =
        variants.findAllByExperimentIdOrderByVariantKeyAsc(experimentId);
    List<EditorialExperimentAssignment> experimentAssignments =
        assignments.findAllByExperimentIdOrderByAssignedAtAsc(experimentId);

    Map<String, MutableVariant> aggregates = new LinkedHashMap<>();
    for (EditorialExperimentVariant variant : experimentVariants) {
      aggregates.put(
          variant.getVariantKey(),
          new MutableVariant(
              variant.getVariantKey(), variant.getName(), experiment.getMinimumSampleSize()));
    }

    long audited = 0;
    long missingAudit = 0;
    long idempotencyKeyCount = 0;
    long unknownVariantAssignments = 0;
    for (EditorialExperimentAssignment assignment : experimentAssignments) {
      MutableVariant aggregate = aggregates.get(assignment.getVariantKey());
      if (aggregate == null) {
        unknownVariantAssignments++;
      } else {
        aggregate.assigned++;
      }
      boolean hasAudit =
          assignment.getAllocationSequence() != null
              && assignment.getAllocationAlgorithmVersion() != null
              && !assignment.getAllocationAlgorithmVersion().isBlank()
              && assignment.getAllocationCountsBefore() != null
              && !assignment.getAllocationCountsBefore().isBlank();
      if (hasAudit) {
        audited++;
      } else {
        missingAudit++;
      }
      if (assignment.getRequestKey() != null && !assignment.getRequestKey().isBlank()) {
        idempotencyKeyCount++;
      }
    }

    EditorialExperimentPerformanceService.ExperimentPerformanceReport performanceReport = null;
    if (experiment.getStatus() != EditorialExperimentStatus.DRAFT) {
      performanceReport = performance.report(experimentId);
      for (EditorialExperimentPerformanceService.VariantPerformance result :
          performanceReport.variants()) {
        MutableVariant aggregate = aggregates.get(result.variantKey());
        if (aggregate != null) {
          aggregate.published = result.publishedCount();
          aggregate.observed = result.observedPublicationCount();
        }
      }
    }

    List<VariantIntegrity> variantResults = new ArrayList<>();
    long minimumAssigned =
        aggregates.values().stream().mapToLong(value -> value.assigned).min().orElse(0);
    long maximumAssigned =
        aggregates.values().stream().mapToLong(value -> value.assigned).max().orElse(0);
    long minimumObserved =
        aggregates.values().stream().mapToLong(value -> value.observed).min().orElse(0);
    boolean allVariantsMeetSample =
        !aggregates.isEmpty()
            && aggregates.values().stream()
                .allMatch(value -> value.observed >= experiment.getMinimumSampleSize());

    for (MutableVariant aggregate : aggregates.values()) {
      double share =
          experimentAssignments.isEmpty()
              ? 0.0
              : Math.round(aggregate.assigned * 1000.0 / experimentAssignments.size()) / 10.0;
      variantResults.add(
          new VariantIntegrity(
              aggregate.variantKey,
              aggregate.name,
              aggregate.assigned,
              share,
              aggregate.published,
              aggregate.observed,
              aggregate.assigned - aggregate.published,
              aggregate.published - aggregate.observed,
              aggregate.observed >= experiment.getMinimumSampleSize()));
    }

    long assignmentCount = experimentAssignments.size();
    double auditCoverage =
        assignmentCount == 0 ? 100.0 : Math.round(audited * 1000.0 / assignmentCount) / 10.0;
    List<String> findings = new ArrayList<>();
    if (experimentVariants.size() < 2) {
      findings.add("Experiment cần ít nhất hai biến thể để so sánh.");
    }
    if (maximumAssigned - minimumAssigned > 1) {
      findings.add(
          "Phân bổ giữa các biến thể đang mất cân bằng; cần kiểm tra các lần gán thủ công.");
    }
    if (missingAudit > 0) {
      findings.add(
          "Một số assignment thiếu metadata kiểm toán; các assignment thủ công/legacy có thể không có metadata này.");
    }
    if (unknownVariantAssignments > 0) {
      findings.add(
          "Có assignment tham chiếu biến thể không còn tồn tại trong cấu hình experiment.");
    }
    if (assignmentCount == 0) {
      findings.add("Chưa có draft nào được phân vào experiment.");
    }
    if (performanceReport != null && !allVariantsMeetSample) {
      findings.add(
          "Chưa đủ publication có snapshot hiệu suất hợp lệ ở mọi biến thể để đánh giá thống kê.");
    }
    if (findings.isEmpty()) {
      findings.add("Không phát hiện vấn đề toàn vẹn dữ liệu theo các kiểm tra hiện có.");
    }

    boolean assignmentIntegrity =
        experimentVariants.size() >= 2
            && unknownVariantAssignments == 0
            && maximumAssigned - minimumAssigned <= 1;
    boolean statisticalDataReady =
        performanceReport != null
            && performanceReport.comparisonEligible()
            && allVariantsMeetSample
            && unknownVariantAssignments == 0;

    return new ExperimentIntegrityReport(
        experiment.getId(),
        experiment.getTitle(),
        experiment.getChannelId(),
        experiment.getStatus(),
        experiment.getMinimumSampleSize(),
        assignmentCount,
        audited,
        missingAudit,
        idempotencyKeyCount,
        auditCoverage,
        maximumAssigned - minimumAssigned,
        unknownVariantAssignments,
        assignmentIntegrity,
        statisticalDataReady,
        variantResults,
        findings,
        "Audit coverage đo metadata của cơ chế phân bổ; không phải mọi assignment thủ công đều có metadata tự động. "
            + "Statistical data ready chỉ xác nhận độ đầy đủ mẫu quan sát theo cấu hình, không khẳng định ý nghĩa thống kê hay quan hệ nhân quả.");
  }

  private static final class MutableVariant {
    private final String variantKey;
    private final String name;
    private long assigned;
    private long published;
    private long observed;

    private MutableVariant(String variantKey, String name, int minimumSampleSize) {
      this.variantKey = variantKey;
      this.name = name;
    }
  }

  public record VariantIntegrity(
      String variantKey,
      String name,
      long assignedDraftCount,
      double assignmentSharePercent,
      long publishedCount,
      long observedPublicationCount,
      long notYetPublishedCount,
      long publishedWithoutEligibleSnapshotCount,
      boolean observationSampleQualified) {}

  public record ExperimentIntegrityReport(
      Long experimentId,
      String title,
      String channelId,
      EditorialExperimentStatus status,
      int minimumSampleSize,
      long assignmentCount,
      long auditedAssignmentCount,
      long assignmentMissingAuditMetadataCount,
      long idempotencyKeyCount,
      double auditCoveragePercent,
      long assignmentImbalance,
      long unknownVariantAssignmentCount,
      boolean assignmentIntegrityPassed,
      boolean statisticalDataReady,
      List<VariantIntegrity> variants,
      List<String> findings,
      String interpretationNote) {
    public ExperimentIntegrityReport {
      variants = List.copyOf(variants);
      findings = List.copyOf(findings);
    }
  }
}
