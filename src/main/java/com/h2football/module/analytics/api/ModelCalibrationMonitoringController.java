package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelCalibrationMonitoringApplicationService;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/model-calibration/seasons/{seasonId}/monitoring")
public class ModelCalibrationMonitoringController {
  private final ModelCalibrationMonitoringApplicationService monitoring;
  public ModelCalibrationMonitoringController(ModelCalibrationMonitoringApplicationService monitoring) {
    this.monitoring = monitoring;
  }
  @GetMapping
  public List<ModelCalibrationMonitoringApplicationService.CalibrationMonitoringReport> monitor(
      @PathVariable Long seasonId, @RequestParam Provider provider,
      @RequestParam(defaultValue = "20") int minimumSampleSize) {
    return monitoring.monitor(seasonId, provider, minimumSampleSize);
  }
}
