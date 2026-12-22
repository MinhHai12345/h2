package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelPredictionDriftApplicationService;
import com.h2football.module.analytics.application.ModelPredictionDriftApplicationService.PredictionDriftReport;
import com.h2football.module.analytics.scheduling.ModelMonitoringAutomationProperties;
import com.h2football.module.identity.domain.model.Provider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/model-monitoring/drift")
public class ModelPredictionDriftController {
  private final ModelPredictionDriftApplicationService drift;
  private final ModelMonitoringAutomationProperties properties;

  public ModelPredictionDriftController(ModelPredictionDriftApplicationService drift,
      ModelMonitoringAutomationProperties properties) {
    this.drift = drift;
    this.properties = properties;
  }

  @GetMapping
  public PredictionDriftReport detect(@PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(required = false) Integer windowSize,
      @RequestParam(required = false) java.math.BigDecimal threshold) {
    return drift.detect(seasonId, provider,
        windowSize == null ? properties.getDriftWindowSize() : windowSize,
        threshold == null ? properties.getDriftThreshold() : threshold);
  }
}
