package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentIntegrityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentIntegrityController {
  private final EditorialExperimentIntegrityService integrity;

  public EditorialExperimentIntegrityController(EditorialExperimentIntegrityService integrity) {
    this.integrity = integrity;
  }

  @GetMapping("/{experimentId}/integrity")
  public EditorialExperimentIntegrityService.ExperimentIntegrityReport report(
      @PathVariable Long experimentId) {
    return integrity.report(experimentId);
  }
}
