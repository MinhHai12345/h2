package com.h2football.module.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class ScorelineDistributionCalculatorTest {
  private final ScorelineDistributionCalculator calculator =
      new ScorelineDistributionCalculator();

  @Test
  void returnsNormalizedScorelineGridAndTopFiveOutcomes() {
    var result =
        calculator.calculate(new BigDecimal("1.55"), new BigDecimal("1.10"));

    assertThat(result.scorelines()).hasSize(121);
    assertThat(result.mostLikelyScorelines()).hasSize(5);
    assertThat(
            result.homeWinProbability()
                .add(result.drawProbability())
                .add(result.awayWinProbability()))
        .isEqualByComparingTo("1.0000000000");
    assertThat(
            result.scorelines().stream()
                .map(ScorelineDistributionCalculator.ScorelineProbability::probability)
                .reduce(BigDecimal.ZERO, BigDecimal::add))
        .isEqualByComparingTo("1.0000000000");
    assertThat(result.scorelineEntropy()).isPositive();
  }

  @Test
  void handlesZeroExpectedGoalsWithoutProducingInvalidProbabilities() {
    var result = calculator.calculate(BigDecimal.ZERO, BigDecimal.ZERO);

    assertThat(result.mostLikelyScorelines().getFirst().homeGoals()).isZero();
    assertThat(result.mostLikelyScorelines().getFirst().awayGoals()).isZero();
    assertThat(result.drawProbability()).isEqualByComparingTo("1.0000000000");
  }

  @Test
  void rejectsMissingAndOutOfRangeExpectedGoals() {
    assertThatThrownBy(() -> calculator.calculate(null, BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> calculator.calculate(new BigDecimal("15.1"), BigDecimal.ONE))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
