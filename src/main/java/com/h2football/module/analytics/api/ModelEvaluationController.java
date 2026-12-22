package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelEvaluationApplicationService;
import com.h2football.module.analytics.application.ModelEvaluationApplicationService.ModelEvaluationReport;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/model-evaluation")
public class ModelEvaluationController {
  private final ModelEvaluationApplicationService evaluation;

  public ModelEvaluationController(ModelEvaluationApplicationService evaluation) {
    this.evaluation = evaluation;
  }

  @GetMapping
  public List<ModelEvaluationReport> find(
      @PathVariable Long seasonId, @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return evaluation.findSeasonEvaluation(seasonId, provider);
  }

  @GetMapping("/comparison")
  public ModelEvaluationApplicationService.ModelComparisonReport compare(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "30") int minimumSampleSize) {
    return evaluation.compareSeasonModels(seasonId, provider, minimumSampleSize);
  }

  @GetMapping("/backtesting")
  public List<ModelEvaluationApplicationService.TemporalBacktestReport> backtest(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "0.70") BigDecimal trainingRatio,
      @RequestParam(defaultValue = "10") int minimumSampleSize) {
    return evaluation.backtestSeasonModels(
        seasonId, provider, trainingRatio, minimumSampleSize);
  }

  @GetMapping("/monitoring")
  public List<ModelEvaluationApplicationService.ModelPerformanceMonitoringReport> monitor(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "20") int windowSize,
      @RequestParam(defaultValue = "10") int minimumSampleSize,
      @RequestParam(defaultValue = "0.20") BigDecimal degradationThreshold) {
    return evaluation.monitorSeasonPerformance(
        seasonId, provider, windowSize, minimumSampleSize, degradationThreshold);
  }

  @PostMapping("/rebuild")
  public List<ModelEvaluationReport> rebuild(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return evaluation.evaluateSeason(seasonId, provider);
  }
}
