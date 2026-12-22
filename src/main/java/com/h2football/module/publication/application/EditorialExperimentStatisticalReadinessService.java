package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.EditorialExperimentStatus;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Applies explicit data-quality gates before exposing an experiment's statistical evaluation. A
 * passed gate is a data-readiness statement, not proof of randomization or causal validity.
 */
@Service
@Transactional(readOnly = true)
public class EditorialExperimentStatisticalReadinessService {
  private final EditorialExperimentIntegrityService integrity;
  private final EditorialExperimentStatisticalEvaluationService evaluation;

  public EditorialExperimentStatisticalReadinessService(
      EditorialExperimentIntegrityService integrity,
      EditorialExperimentStatisticalEvaluationService evaluation) {
    this.integrity = integrity;
    this.evaluation = evaluation;
  }

  public StatisticalReadinessReport assess(Long experimentId) {
    EditorialExperimentIntegrityService.ExperimentIntegrityReport integrityReport =
        integrity.report(experimentId);
    EditorialExperimentStatisticalEvaluationService.StatisticalEvaluation evaluationReport =
        integrityReport.status() == EditorialExperimentStatus.DRAFT
            ? null
            : evaluation.evaluate(experimentId);

    List<String> blockers = new ArrayList<>();
    List<String> warnings = new ArrayList<>();

    if (integrityReport.variants().size() < 2) {
      blockers.add("Cần ít nhất hai variant đã cấu hình.");
    }
    if (integrityReport.assignmentCount() == 0) {
      blockers.add("Experiment chưa có assignment.");
    }
    if (integrityReport.unknownVariantAssignmentCount() > 0) {
      blockers.add("Có assignment tham chiếu variant không tồn tại.");
    }
    if (evaluationReport == null) {
      blockers.add("Experiment phải được bắt đầu trước khi đánh giá thống kê.");
    }
    if (evaluationReport == null || !evaluationReport.comparisonEligible()) {
      blockers.add("Performance data chưa đạt điều kiện so sánh của experiment.");
    }
    if (integrityReport.variants().stream()
        .anyMatch(variant -> !variant.observationSampleQualified())) {
      blockers.add(
          "Ít nhất một variant chưa đạt minimum sample size về publication có snapshot hợp lệ.");
    }
    if (evaluationReport == null
        || evaluationReport.variantIntervals().size() != integrityReport.variants().size()
        || evaluationReport.variantIntervals().stream()
            .anyMatch(interval -> !interval.intervalAvailable())) {
      blockers.add(
          "Không thể tính khoảng tin cậy cho tất cả variant; cần dữ liệu lượt xem và mẫu hợp lệ.");
    }

    if (!integrityReport.assignmentIntegrityPassed()) {
      warnings.add("Phân bổ draft không cân bằng hoặc có cấu hình variant cần rà soát.");
    }
    if (integrityReport.assignmentMissingAuditMetadataCount() > 0) {
      warnings.add(
          "Có assignment thiếu metadata kiểm toán; cần xem xét nguy cơ sai lệch do phân nhóm thủ công hoặc dữ liệu legacy.");
    }
    if (integrityReport.auditedAssignmentCount() == 0) {
      warnings.add("Không có assignment nào mang đầy đủ audit metadata của cơ chế phân bổ.");
    }

    ReadinessStatus status =
        !blockers.isEmpty()
            ? ReadinessStatus.BLOCKED
            : warnings.isEmpty() ? ReadinessStatus.READY : ReadinessStatus.READY_WITH_WARNINGS;

    return new StatisticalReadinessReport(
        integrityReport.experimentId(),
        integrityReport.title(),
        status,
        blockers.isEmpty(),
        blockers,
        warnings,
        integrityReport.assignmentCount(),
        integrityReport.auditedAssignmentCount(),
        integrityReport.assignmentMissingAuditMetadataCount(),
        integrityReport.assignmentImbalance(),
        integrityReport.minimumSampleSize(),
        integrityReport.variants().stream()
            .map(
                variant ->
                    new VariantReadiness(
                        variant.variantKey(),
                        variant.assignedDraftCount(),
                        variant.publishedCount(),
                        variant.observedPublicationCount(),
                        variant.observationSampleQualified()))
            .toList(),
        status == ReadinessStatus.BLOCKED
            ? "Chưa được xem kết quả đánh giá thống kê là đủ điều kiện; xử lý blockers và đánh giá lại."
            : "Dữ liệu đạt điều kiện cấu trúc để xem các ước lượng thống kê hiện có. Kết quả vẫn mang tính quan sát và không chứng minh quan hệ nhân quả.");
  }

  public enum ReadinessStatus {
    BLOCKED,
    READY_WITH_WARNINGS,
    READY
  }

  public record VariantReadiness(
      String variantKey,
      long assignedDraftCount,
      long publishedCount,
      long observedPublicationCount,
      boolean minimumSampleReached) {}

  public record StatisticalReadinessReport(
      Long experimentId,
      String title,
      ReadinessStatus status,
      boolean statisticalEvaluationAllowed,
      List<String> blockers,
      List<String> warnings,
      long assignmentCount,
      long auditedAssignmentCount,
      long assignmentMissingAuditMetadataCount,
      long assignmentImbalance,
      int minimumSampleSize,
      List<VariantReadiness> variants,
      String interpretationNote) {
    public StatisticalReadinessReport {
      blockers = List.copyOf(blockers);
      warnings = List.copyOf(warnings);
      variants = List.copyOf(variants);
    }
  }
}
