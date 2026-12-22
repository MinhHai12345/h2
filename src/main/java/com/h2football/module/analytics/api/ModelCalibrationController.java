package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelCalibrationApplicationService;
import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.Method;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/model-calibration")
public class ModelCalibrationController {
  private final ModelCalibrationApplicationService calibration;
  public ModelCalibrationController(ModelCalibrationApplicationService calibration) {
    this.calibration = calibration;
  }
  @PostMapping("/seasons/{seasonId}/fit")
  @ResponseStatus(HttpStatus.CREATED)
  public ModelCalibrationApplicationService.CalibrationReport fit(@PathVariable Long seasonId,
      @RequestParam Provider provider, @RequestParam String modelVersion,
      @RequestParam(defaultValue = "ISOTONIC") Method method,
      @RequestParam(defaultValue = "0.70") double trainingRatio,
      @RequestParam(defaultValue = "30") int minimumSampleSize) {
    return calibration.fit(seasonId, provider, modelVersion, method, trainingRatio, minimumSampleSize);
  }
  @GetMapping("/artifacts")
  public List<ModelCalibrationArtifact> list(@RequestParam Provider provider,
      @RequestParam String modelVersion) {
    return calibration.list(provider, modelVersion);
  }
}
