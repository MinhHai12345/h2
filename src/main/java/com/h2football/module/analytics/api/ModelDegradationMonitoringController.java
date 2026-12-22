package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelDegradationMonitoringApplicationService.ModelMonitoringReport;
import com.h2football.module.analytics.application.ModelMonitoringOperationsApplicationService;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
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
@RequestMapping("/api/v1/seasons/{seasonId}/model-monitoring")
public class ModelDegradationMonitoringController {
  private final ModelMonitoringOperationsApplicationService operations;

  public ModelDegradationMonitoringController(
      ModelMonitoringOperationsApplicationService operations) {
    this.operations = operations;
  }

  @GetMapping
  public ModelMonitoringReport monitor(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "20") int windowSize,
      @RequestParam(defaultValue = "25") BigDecimal thresholdPercent) {
    return operations.monitor(seasonId, provider, windowSize, thresholdPercent);
  }

  @GetMapping("/history")
  public List<ModelMonitoringRun> history(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.history(seasonId, provider);
  }

  @GetMapping("/alerts")
  public List<ModelMonitoringAlert> alerts(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.alerts(seasonId, provider);
  }

  @PostMapping("/alerts/{alertId}/acknowledge")
  public ModelMonitoringAlert acknowledge(
      @PathVariable Long alertId, @RequestParam String actor) {
    return operations.acknowledge(alertId, actor);
  }

  @PostMapping("/alerts/{alertId}/resolve")
  public ModelMonitoringAlert resolve(@PathVariable Long alertId, @RequestParam String actor) {
    return operations.resolve(alertId, actor);
  }
}
