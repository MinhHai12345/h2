package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelDegradationMonitoringApplicationService;
import com.h2football.module.analytics.application.ModelMonitoringOperationsApplicationService;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/model-monitoring")
public class ModelMonitoringOperationsController {
  private final ModelMonitoringOperationsApplicationService operations;
  public ModelMonitoringOperationsController(ModelMonitoringOperationsApplicationService operations) {
    this.operations = operations;
  }

  @GetMapping("/history")
  public List<ModelMonitoringRun> history(@PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.history(seasonId, provider);
  }

  @GetMapping("/alerts")
  public List<ModelMonitoringAlert> alerts(@PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.alerts(seasonId, provider);
  }

  @PostMapping("/alerts/{alertId}/acknowledge")
  public ModelMonitoringAlert acknowledge(@PathVariable Long alertId, @RequestParam String actor) {
    return operations.acknowledge(alertId, actor);
  }

  @PostMapping("/alerts/{alertId}/resolve")
  public ModelMonitoringAlert resolve(@PathVariable Long alertId, @RequestParam String actor) {
    return operations.resolve(alertId, actor);
  }
}
