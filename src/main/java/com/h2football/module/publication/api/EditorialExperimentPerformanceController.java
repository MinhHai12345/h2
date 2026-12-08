package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentPerformanceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentPerformanceController {
  private final EditorialExperimentPerformanceService performance;

  public EditorialExperimentPerformanceController(
      EditorialExperimentPerformanceService performance) {
    this.performance = performance;
  }

  @GetMapping("/{experimentId}/performance")
  public EditorialExperimentPerformanceService.ExperimentPerformanceReport report(
      @PathVariable Long experimentId) {
    return performance.report(experimentId);
  }
}
