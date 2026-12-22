package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.CalibrationArtifactStatus;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.analytics.domain.repository.ModelCalibrationArtifactRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ModelCalibrationGovernanceApplicationService {
  private final ModelCalibrationArtifactRepository artifacts;
  private final Clock clock;

  public ModelCalibrationGovernanceApplicationService(
      ModelCalibrationArtifactRepository artifacts, Clock clock) {
    this.artifacts = artifacts;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<ModelCalibrationArtifact> history(Provider provider, String modelVersion) {
    validateScope(provider, modelVersion);
    return artifacts.findAllByProviderAndModelVersionOrderByRegisteredAtDesc(provider, modelVersion);
  }

  public ModelCalibrationArtifact requestApproval(Long id, String requester, String reason) {
    ModelCalibrationArtifact artifact = lock(id);
    artifact.requestApproval(requester, reason, Instant.now(clock));
    return artifacts.save(artifact);
  }

  public ModelCalibrationArtifact approve(Long id, String reviewer, String reason) {
    ModelCalibrationArtifact artifact = lock(id);
    artifact.approve(reviewer, reason, Instant.now(clock));
    return artifacts.save(artifact);
  }

  public ModelCalibrationArtifact reject(Long id, String reviewer, String reason) {
    ModelCalibrationArtifact artifact = lock(id);
    artifact.reject(reviewer, reason, Instant.now(clock));
    return artifacts.save(artifact);
  }

  public ModelCalibrationArtifact activate(Long id) {
    ModelCalibrationArtifact reference = find(id);
    List<ModelCalibrationArtifact> scoped = artifacts
        .findAllByProviderAndModelVersionForUpdate(reference.getProvider(), reference.getModelVersion());
    ModelCalibrationArtifact target = scoped.stream().filter(item -> item.getId().equals(id))
        .findFirst().orElseThrow(() -> new IllegalArgumentException("Calibration artifact was not found"));
    if (target.getStatus() != CalibrationArtifactStatus.APPROVED) {
      throw new IllegalStateException("Only an independently approved calibration artifact can be activated");
    }
    scoped.stream().filter(item -> item.getStatus() == CalibrationArtifactStatus.ACTIVE)
        .forEach(item -> { item.retire(Instant.now(clock)); artifacts.save(item); });
    target.activate(Instant.now(clock));
    return artifacts.save(target);
  }

  public ModelCalibrationArtifact rollback(Long targetId, String actor, String reason) {
    validateAudit(actor, reason);
    ModelCalibrationArtifact reference = find(targetId);
    List<ModelCalibrationArtifact> scoped = artifacts
        .findAllByProviderAndModelVersionForUpdate(reference.getProvider(), reference.getModelVersion());
    ModelCalibrationArtifact target = scoped.stream().filter(item -> item.getId().equals(targetId))
        .findFirst().orElseThrow(() -> new IllegalArgumentException("Calibration artifact was not found"));
    if (target.getStatus() != CalibrationArtifactStatus.RETIRED) {
      throw new IllegalStateException("Rollback target must be a previously active calibration artifact");
    }
    scoped.stream().filter(item -> item.getStatus() == CalibrationArtifactStatus.ACTIVE)
        .forEach(item -> { item.retire(Instant.now(clock)); artifacts.save(item); });
    target.restore(Instant.now(clock), actor, reason);
    return artifacts.save(target);
  }

  private ModelCalibrationArtifact find(Long id) {
    if (id == null || id < 1) throw new IllegalArgumentException("artifactId must be positive");
    return artifacts.findById(id).orElseThrow(() -> new IllegalArgumentException("Calibration artifact was not found"));
  }

  private ModelCalibrationArtifact lock(Long id) {
    if (id == null || id < 1) throw new IllegalArgumentException("artifactId must be positive");
    return artifacts.findByIdForUpdate(id)
        .orElseThrow(() -> new IllegalArgumentException("Calibration artifact was not found"));
  }

  private void validateScope(Provider provider, String version) {
    if (provider == null || version == null || version.isBlank()) {
      throw new IllegalArgumentException("Provider and modelVersion are required");
    }
  }

  private void validateAudit(String actor, String reason) {
    if (actor == null || actor.isBlank() || actor.trim().length() > 100
        || reason == null || reason.isBlank() || reason.trim().length() > 1000) {
      throw new IllegalArgumentException("Valid actor and reason are required");
    }
  }
}
