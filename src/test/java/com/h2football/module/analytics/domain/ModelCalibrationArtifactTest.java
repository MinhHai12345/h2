package com.h2football.module.analytics.domain;

import static org.junit.jupiter.api.Assertions.*;

import com.h2football.module.analytics.domain.model.CalibrationArtifactStatus;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ModelCalibrationArtifactTest {
  private ModelCalibrationArtifact artifact() {
    return new ModelCalibrationArtifact(Provider.SOFASCORE, "model-v1", "isotonic-v1",
        "ISOTONIC", "{\"method\":\"ISOTONIC\",\"classes\":[]}", 50,
        Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"));
  }

  @Test void requiresIndependentReviewerAndMovesThroughApprovalBeforeActivation() {
    ModelCalibrationArtifact artifact = artifact();
    Instant now = Instant.parse("2026-03-01T00:00:00Z");
    artifact.requestApproval("analyst-a", "Holdout quality reviewed", now);
    assertEquals(CalibrationArtifactStatus.PENDING_APPROVAL, artifact.getStatus());
    assertThrows(IllegalStateException.class,
        () -> artifact.approve("analyst-a", "Self approval", now));
    artifact.approve("reviewer-b", "Independent review passed", now);
    artifact.activate(now);
    assertEquals(CalibrationArtifactStatus.ACTIVE, artifact.getStatus());
  }

  @Test void supportsRetirementAndAuditedIndependentRollback() {
    ModelCalibrationArtifact artifact = artifact();
    Instant now = Instant.parse("2026-03-01T00:00:00Z");
    artifact.requestApproval("analyst-a", "Request", now);
    artifact.approve("reviewer-b", "Approved", now);
    artifact.activate(now);
    artifact.retire(now.plusSeconds(60));
    artifact.restore(now.plusSeconds(120), "operator-c", "Restore stable version");
    assertEquals(CalibrationArtifactStatus.ACTIVE, artifact.getStatus());
  }
}
