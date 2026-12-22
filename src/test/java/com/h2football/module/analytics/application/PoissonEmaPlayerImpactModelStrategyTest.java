package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PoissonEmaPlayerImpactModelStrategyTest {
  private final PoissonEmaPlayerImpactModelStrategy strategy =
      new PoissonEmaPlayerImpactModelStrategy(new MatchAnalyticsCalculator());

  @Test
  void preservesExistingV3CalculationPipeline() {
    AnalyticsModelOutput output =
        strategy.calculate(
            new AnalyticsModelInput(
                new BigDecimal("1.200000"),
                new BigDecimal("1.100000"),
                new BigDecimal("0.800000"),
                new BigDecimal("0.400000"),
                new BigDecimal("0.700000"),
                new BigDecimal("0.200000"),
                new BigDecimal("0.300000"),
                new BigDecimal("0.600000"),
                new BigDecimal("100")));

    assertThat(strategy.modelVersion()).isEqualTo("poisson-ema-player-impact-readiness-v3");
    assertThat(output.homeExpectedGoals()).isEqualByComparingTo("1.278360");
    assertThat(output.awayExpectedGoals()).isEqualByComparingTo("1.039170");
    assertThat(
            output
                .probabilities()
                .homeWin()
                .add(output.probabilities().draw())
                .add(output.probabilities().awayWin()))
        .isEqualByComparingTo("1.00000000");
    assertThat(output.matchAttractivenessIndex()).isNotNull();
  }
}
