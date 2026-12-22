package com.h2football.module.analytics.domain.model;

import com.h2football.entity.AuditableEntity;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "analytics_model_calibration_artifacts",
    uniqueConstraints = @UniqueConstraint(name = "uk_calibration_artifact_version",
        columnNames = {"provider", "model_version", "calibration_version"}))
public class ModelCalibrationArtifact extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
  @Enumerated(EnumType.STRING) @Column(nullable = false, length = 40, updatable = false)
  private Provider provider;
  @Column(name = "model_version", nullable = false, length = 40, updatable = false)
  private String modelVersion;
  @Column(name = "calibration_version", nullable = false, length = 64, updatable = false)
  private String calibrationVersion;
  @Column(name = "calibration_method", nullable = false, length = 20, updatable = false)
  private String calibrationMethod;
  @Lob @Column(name = "parameters_json", nullable = false, updatable = false)
  private String parametersJson;
  @Column(name = "training_sample_size", nullable = false, updatable = false)
  private int trainingSampleSize;
  @Column(name = "training_cutoff_at", nullable = false, updatable = false)
  private Instant trainingCutoffAt;
  @Column(name = "registered_at", nullable = false, updatable = false)
  private Instant registeredAt;
  @Enumerated(EnumType.STRING) @Column(nullable = false, length = 24)
  private CalibrationArtifactStatus status = CalibrationArtifactStatus.STORED_NOT_ACTIVATED;
  @Column(name = "requested_by", length = 100) private String requestedBy;
  @Column(name = "requested_at") private Instant requestedAt;
  @Column(name = "reviewed_by", length = 100) private String reviewedBy;
  @Column(name = "review_reason", length = 1000) private String reviewReason;
  @Column(name = "reviewed_at") private Instant reviewedAt;
  @Column(name = "activated_at") private Instant activatedAt;
  @Column(name = "retired_at") private Instant retiredAt;
  @Column(name = "rollback_actor", length = 100) private String rollbackActor;
  @Column(name = "rollback_reason", length = 1000) private String rollbackReason;

  protected ModelCalibrationArtifact() {}
  public ModelCalibrationArtifact(Provider provider, String modelVersion, String version,
      String method, String parameters, int sampleSize, Instant cutoff, Instant registeredAt) {
    if (provider == null || modelVersion == null || modelVersion.isBlank()
        || modelVersion.length() > 40 || version == null || version.isBlank()
        || version.length() > 64 || method == null || parameters == null
        || sampleSize < 2 || cutoff == null || registeredAt == null) {
      throw new IllegalArgumentException("Valid immutable calibration artifact metadata is required");
    }
    this.provider = provider; this.modelVersion = modelVersion;
    this.calibrationVersion = version; this.calibrationMethod = method;
    this.parametersJson = parameters; this.trainingSampleSize = sampleSize;
    this.trainingCutoffAt = cutoff; this.registeredAt = registeredAt;
  }
  public Long getId() { return id; }
  public Provider getProvider() { return provider; }
  public String getModelVersion() { return modelVersion; }
  public String getCalibrationVersion() { return calibrationVersion; }
  public String getCalibrationMethod() { return calibrationMethod; }
  public String getParametersJson() { return parametersJson; }
  public int getTrainingSampleSize() { return trainingSampleSize; }
  public Instant getTrainingCutoffAt() { return trainingCutoffAt; }
  public Instant getRegisteredAt() { return registeredAt; }

  public CalibrationArtifactStatus getStatus() { return status; }
  public String getRequestedBy() { return requestedBy; }
  public String getReviewedBy() { return reviewedBy; }
  public String getReviewReason() { return reviewReason; }
  public Instant getActivatedAt() { return activatedAt; }
  public Instant getRetiredAt() { return retiredAt; }
  public void requestApproval(String actor, String reason, Instant at) {
    validateAudit(actor, reason, at);
    if (status != CalibrationArtifactStatus.STORED_NOT_ACTIVATED) throw new IllegalStateException("Only a stored artifact can be submitted");
    requestedBy = actor.trim(); requestedAt = at; status = CalibrationArtifactStatus.PENDING_APPROVAL;
  }
  public void approve(String reviewer, String reason, Instant at) {
    validateAudit(reviewer, reason, at);
    if (status != CalibrationArtifactStatus.PENDING_APPROVAL || reviewer.trim().equals(requestedBy))
      throw new IllegalStateException("Approval requires a different reviewer and a pending artifact");
    reviewedBy = reviewer.trim(); reviewReason = reason.trim(); reviewedAt = at; status = CalibrationArtifactStatus.APPROVED;
  }
  public void reject(String reviewer, String reason, Instant at) {
    validateAudit(reviewer, reason, at);
    if (status != CalibrationArtifactStatus.PENDING_APPROVAL || reviewer.trim().equals(requestedBy))
      throw new IllegalStateException("Rejection requires a different reviewer and a pending artifact");
    reviewedBy = reviewer.trim(); reviewReason = reason.trim(); reviewedAt = at; status = CalibrationArtifactStatus.REJECTED;
  }
  public void activate(Instant at) {
    if (status != CalibrationArtifactStatus.APPROVED || at == null) throw new IllegalStateException("Only an approved artifact can be activated");
    status = CalibrationArtifactStatus.ACTIVE; activatedAt = at; retiredAt = null;
  }
  public void retire(Instant at) {
    if (status != CalibrationArtifactStatus.ACTIVE || at == null) throw new IllegalStateException("Only an active artifact can be retired");
    status = CalibrationArtifactStatus.RETIRED; retiredAt = at;
  }
  public void restore(Instant at, String actor, String reason) {
    validateAudit(actor, reason, at);
    if (status != CalibrationArtifactStatus.RETIRED) throw new IllegalStateException("Only a retired artifact can be restored");
    status = CalibrationArtifactStatus.ACTIVE; activatedAt = at; retiredAt = null;
    rollbackActor = actor.trim(); rollbackReason = reason.trim();
  }
  private void validateAudit(String actor, String reason, Instant at) {
    if (actor == null || actor.isBlank() || actor.trim().length() > 100 || reason == null
        || reason.isBlank() || reason.trim().length() > 1000 || at == null)
      throw new IllegalArgumentException("Valid actor, reason and timestamp are required");
  }

}
