package com.h2football.module.analytics.application;

import org.springframework.stereotype.Component;

@Component
public class PoissonEmaPlayerImpactModelStrategy implements AnalyticsModelStrategy {
  public static final String MODEL_VERSION = "poisson-ema-player-impact-readiness-v3";
  private final MatchAnalyticsCalculator calculator;

  public PoissonEmaPlayerImpactModelStrategy(MatchAnalyticsCalculator calculator) {
    this.calculator = calculator;
  }

  @Override
  public String modelVersion() {
    return MODEL_VERSION;
  }

  @Override
  public AnalyticsModelOutput calculate(AnalyticsModelInput input) {
    if (input == null) throw new IllegalArgumentException("Model input is required");
    var home =
        calculator.adjustExpectedGoals(
            input.baseHomeExpectedGoals(), input.homeForm(), input.awayForm());
    var away =
        calculator.adjustExpectedGoals(
            input.baseAwayExpectedGoals(), input.awayForm(), input.homeForm());
    home =
        calculator.adjustExpectedGoalsByPlayerImpact(
            home,
            input.homeAttackingIndex(),
            input.awayDefensiveIndex(),
            input.combinedLineupCoveragePercent());
    away =
        calculator.adjustExpectedGoalsByPlayerImpact(
            away,
            input.awayAttackingIndex(),
            input.homeDefensiveIndex(),
            input.combinedLineupCoveragePercent());
    var probabilities = calculator.calculateProbabilities(home, away);
    return new AnalyticsModelOutput(
        home, away, probabilities, calculator.calculateMatchAttractivenessIndex(home, away));
  }
}
