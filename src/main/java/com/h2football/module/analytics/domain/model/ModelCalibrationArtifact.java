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
}
