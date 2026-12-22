package com.h2football.module.analytics.application;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.*;
import com.h2football.module.analytics.domain.model.CalibrationArtifactStatus;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.analytics.domain.repository.ModelCalibrationArtifactRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ModelCalibrationRuntimeApplicationServiceTest {
  @Test void appliesOnlyActiveArtifactAndPreservesProbabilitySimplex() {
    ProbabilityCalibrationEngine engine = new ProbabilityCalibrationEngine();
    FittedModel model = engine.fit(java.util.List.of(
        new Observation(.6,.2,.2,"HOME"), new Observation(.5,.3,.2,"HOME"),
        new Observation(.2,.6,.2,"DRAW"), new Observation(.2,.5,.3,"DRAW"),
        new Observation(.2,.2,.6,"AWAY"), new Observation(.3,.2,.5,"AWAY")),
        Method.ISOTONIC, 2);
    ModelCalibrationArtifact artifact = new ModelCalibrationArtifact(Provider.SOFASCORE,
        "model-v1", "calibration-v1", "ISOTONIC", engine.serialize(model), 6,
        Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-02-01T00:00:00Z"));
    artifact.requestApproval("author", "review", Instant.now());
    artifact.approve("reviewer", "approved", Instant.now());
    artifact.activate(Instant.now());
    ModelCalibrationArtifactRepository repository = mock(ModelCalibrationArtifactRepository.class);
    when(repository.findFirstByProviderAndModelVersionAndStatus(Provider.SOFASCORE,
        "model-v1", CalibrationArtifactStatus.ACTIVE)).thenReturn(Optional.of(artifact));
    var service = new ModelCalibrationRuntimeApplicationService(repository, engine, new ObjectMapper());

    var result = service.calibrate(Provider.SOFASCORE, "model-v1",
        new BigDecimal("0.50"), new BigDecimal("0.30"), new BigDecimal("0.20"));

    assertEquals("calibration-v1", result.calibrationVersion());
    assertEquals(1.0, result.home().doubleValue() + result.draw().doubleValue()
        + result.away().doubleValue(), 1.0e-6);
  }

  @Test void returnsOriginalProbabilitiesWhenNoActiveArtifactExists() {
    ModelCalibrationArtifactRepository repository = mock(ModelCalibrationArtifactRepository.class);
    when(repository.findFirstByProviderAndModelVersionAndStatus(Provider.SOFASCORE,
        "model-v1", CalibrationArtifactStatus.ACTIVE)).thenReturn(Optional.empty());
    var service = new ModelCalibrationRuntimeApplicationService(repository,
        new ProbabilityCalibrationEngine(), new ObjectMapper());

    var result = service.calibrate(Provider.SOFASCORE, "model-v1",
        new BigDecimal("0.50"), new BigDecimal("0.30"), new BigDecimal("0.20"));

    assertNull(result.calibrationVersion());
    assertEquals(new BigDecimal("0.50"), result.home());
  }
}
