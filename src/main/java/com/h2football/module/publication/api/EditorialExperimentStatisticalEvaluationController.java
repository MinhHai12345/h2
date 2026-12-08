package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentStatisticalEvaluationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentStatisticalEvaluationController {
  private final EditorialExperimentStatisticalEvaluationService evaluation;

  public EditorialExperimentStatisticalEvaluationController(
      EditorialExperimentStatisticalEvaluationService evaluation) {
    this.evaluation = evaluation;
  }

  @GetMapping("/{experimentId}/statistical-evaluation")
  public EditorialExperimentStatisticalEvaluationService.StatisticalEvaluation evaluate(
      @PathVariable Long experimentId) {
    return evaluation.evaluate(experimentId);
  }
}
