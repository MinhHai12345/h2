package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelDegradationMonitoringApplicationService.ModelMonitoringReport;
import com.h2football.module.analytics.application.ModelMonitoringOperationsApplicationService;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/model-monitoring")
public class ModelDegradationMonitoringController {
  private final ModelMonitoringOperationsApplicationService operations;
  private final String adminKey;

  public ModelDegradationMonitoringController(
      ModelMonitoringOperationsApplicationService operations,
      @Value("${app.ingestion.operations.api-key:}") String adminKey) {
    this.operations = operations;
    this.adminKey = adminKey;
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
      @PathVariable Long seasonId, @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.history(seasonId, provider);
  }

  @GetMapping("/alerts")
  public List<ModelMonitoringAlert> alerts(
      @PathVariable Long seasonId, @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return operations.alerts(seasonId, provider);
  }

  @PostMapping("/alerts/{alertId}/acknowledge")
  public ModelMonitoringAlert acknowledge(
      @PathVariable Long alertId,
      @RequestParam String actor,
      @RequestHeader("X-Ingestion-Admin-Key") String suppliedKey) {
    requireAdmin(suppliedKey);
    return operations.acknowledge(alertId, actor);
  }

  @PostMapping("/alerts/{alertId}/resolve")
  public ModelMonitoringAlert resolve(
      @PathVariable Long alertId,
      @RequestParam String actor,
      @RequestHeader("X-Ingestion-Admin-Key") String suppliedKey) {
    requireAdmin(suppliedKey);
    return operations.resolve(alertId, actor);
  }

  private void requireAdmin(String suppliedKey) {
    if (adminKey == null
        || adminKey.isBlank()
        || suppliedKey == null
        || !MessageDigest.isEqual(
            adminKey.getBytes(StandardCharsets.UTF_8),
            suppliedKey.getBytes(StandardCharsets.UTF_8))) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid operations key");
    }
  }
}
