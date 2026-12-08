package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentStatisticalReadinessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentStatisticalReadinessController {
  private final EditorialExperimentStatisticalReadinessService readiness;

  public EditorialExperimentStatisticalReadinessController(
      EditorialExperimentStatisticalReadinessService readiness) {
    this.readiness = readiness;
  }

  @GetMapping("/{experimentId}/statistical-readiness")
  public EditorialExperimentStatisticalReadinessService.StatisticalReadinessReport assess(
      @PathVariable Long experimentId) {
    return readiness.assess(experimentId);
  }
}
