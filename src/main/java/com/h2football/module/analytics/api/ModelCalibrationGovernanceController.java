package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelCalibrationGovernanceApplicationService;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/model-calibration/artifacts")
public class ModelCalibrationGovernanceController {
  private final ModelCalibrationGovernanceApplicationService governance;
  public ModelCalibrationGovernanceController(ModelCalibrationGovernanceApplicationService governance) {
    this.governance = governance;
  }
  @GetMapping
  public List<ModelCalibrationArtifact> history(@RequestParam Provider provider,
      @RequestParam String modelVersion) {
    return governance.history(provider, modelVersion);
  }
  @PostMapping("/{id}/request-approval")
  public ModelCalibrationArtifact request(@PathVariable Long id, @RequestBody AuditRequest request) {
    return governance.requestApproval(id, request.actor(), request.reason());
  }
  @PostMapping("/{id}/approve")
  public ModelCalibrationArtifact approve(@PathVariable Long id, @RequestBody AuditRequest request) {
    return governance.approve(id, request.actor(), request.reason());
  }
  @PostMapping("/{id}/reject")
  public ModelCalibrationArtifact reject(@PathVariable Long id, @RequestBody AuditRequest request) {
    return governance.reject(id, request.actor(), request.reason());
  }
  @PostMapping("/{id}/activate")
  public ModelCalibrationArtifact activate(@PathVariable Long id) {
    return governance.activate(id);
  }
  @PostMapping("/{id}/rollback")
  public ModelCalibrationArtifact rollback(@PathVariable Long id, @RequestBody AuditRequest request) {
    return governance.rollback(id, request.actor(), request.reason());
  }
  public record AuditRequest(String actor, String reason) {}
}
