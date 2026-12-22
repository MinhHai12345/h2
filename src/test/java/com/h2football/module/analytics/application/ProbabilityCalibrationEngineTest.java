package com.h2football.module.analytics.application;

import static org.junit.jupiter.api.Assertions.*;

import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProbabilityCalibrationEngineTest {
  private final ProbabilityCalibrationEngine engine = new ProbabilityCalibrationEngine();

  @Test void isotonicFitProducesMonotonicMappingAndNormalizedProbabilities() {
    List<Observation> training = sample();
    FittedModel model = engine.fit(training, Method.ISOTONIC, 2);
    double[] calibrated = engine.apply(model, training.get(0));
    assertEquals(1.0, calibrated[0] + calibrated[1] + calibrated[2], 1.0e-9);
    assertTrue(calibrated[0] >= 0 && calibrated[1] >= 0 && calibrated[2] >= 0);
    for (int c = 0; c < 3; c++) {
      List<Knot> knots = model.classes().get(c).knots();
      for (int i = 1; i < knots.size(); i++) assertTrue(knots.get(i).value() >= knots.get(i - 1).value());
    }
  }

  @Test void plattFitReturnsFiniteNormalizedProbabilitiesAndHoldoutMetrics() {
    List<Observation> training = sample();
    FittedModel model = engine.fit(training, Method.PLATT, 2);
    Evaluation evaluation = engine.evaluate(training, model);
    assertTrue(Double.isFinite(evaluation.after().logLoss()));
    assertEquals(1.0, engine.apply(model, training.get(0))[0]
        + engine.apply(model, training.get(0))[1] + engine.apply(model, training.get(0))[2], 1.0e-9);
  }

  @Test void rejectsInsufficientTrainingData() {
    assertThrows(IllegalArgumentException.class,
        () -> engine.fit(List.of(sample().get(0)), Method.ISOTONIC, 2));
  }

  private List<Observation> sample() {
    List<Observation> result = new ArrayList<>();
    for (int i = 0; i < 60; i++) {
      String outcome = i % 3 == 0 ? "HOME" : i % 3 == 1 ? "DRAW" : "AWAY";
      double home = 0.2 + (i % 5) * 0.03;
      double draw = 0.3;
      double away = 1.0 - home - draw;
      result.add(new Observation(home, draw, away, outcome));
    }
    return result;
  }
}
