package com.h2football.module.analytics.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.FittedModel;
import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.Observation;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.analytics.domain.repository.ModelCalibrationArtifactRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ModelCalibrationRuntimeApplicationService {
  private final ModelCalibrationArtifactRepository artifacts;
  private final ProbabilityCalibrationEngine engine;
  private final ObjectMapper objectMapper;

  public ModelCalibrationRuntimeApplicationService(ModelCalibrationArtifactRepository artifacts,
      ProbabilityCalibrationEngine engine, ObjectMapper objectMapper) {
    this.artifacts = artifacts;
    this.engine = engine;
    this.objectMapper = objectMapper;
  }

  @Transactional(readOnly = true)
  public CalibratedProbabilities calibrate(Provider provider, String modelVersion,
      BigDecimal home, BigDecimal draw, BigDecimal away) {
    if (provider == null || modelVersion == null || modelVersion.isBlank()
        || home == null || draw == null || away == null) {
      throw new IllegalArgumentException("Provider, model version and probabilities are required");
    }
    ModelCalibrationArtifact artifact = artifacts
        .findFirstByProviderAndModelVersionAndStatus(provider, modelVersion,
            com.h2football.module.analytics.domain.model.CalibrationArtifactStatus.ACTIVE)
        .orElse(null);
    if (artifact == null) return new CalibratedProbabilities(home, draw, away, null);
    try {
      FittedModel fitted = objectMapper.readValue(artifact.getParametersJson(), FittedModel.class);
      double[] values = engine.apply(fitted, new Observation(home.doubleValue(),
          draw.doubleValue(), away.doubleValue(), "HOME"));
      return new CalibratedProbabilities(BigDecimal.valueOf(values[0]),
          BigDecimal.valueOf(values[1]), BigDecimal.valueOf(values[2]),
          artifact.getCalibrationVersion());
    } catch (Exception exception) {
      throw new IllegalStateException("Active calibration artifact cannot be loaded", exception);
    }
  }

  public record CalibratedProbabilities(BigDecimal home, BigDecimal draw, BigDecimal away,
      String calibrationVersion) {}
}
