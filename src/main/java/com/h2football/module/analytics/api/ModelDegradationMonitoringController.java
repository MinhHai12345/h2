package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelDegradationMonitoringApplicationService;
import com.h2football.module.analytics.application.ModelDegradationMonitoringApplicationService.ModelMonitoringReport;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/model-monitoring")
public class ModelDegradationMonitoringController {
  private final ModelDegradationMonitoringApplicationService monitoring;

  public ModelDegradationMonitoringController(
      ModelDegradationMonitoringApplicationService monitoring) {
    this.monitoring = monitoring;
  }

  @GetMapping
  public ModelMonitoringReport monitor(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "20") int windowSize,
      @RequestParam(defaultValue = "25") BigDecimal thresholdPercent) {
    return monitoring.monitor(seasonId, provider, windowSize, thresholdPercent);
  }
}
