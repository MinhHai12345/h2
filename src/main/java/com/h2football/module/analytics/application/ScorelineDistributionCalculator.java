package com.h2football.module.analytics.application;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class ScorelineDistributionCalculator {
  private static final int MAX_GOALS = 10;
  private static final int SCALE = 10;
  private static final BigDecimal ONE = BigDecimal.ONE;

  public ScorelineDistribution calculate(BigDecimal homeExpectedGoals, BigDecimal awayExpectedGoals) {
    validateExpectedGoals(homeExpectedGoals, "homeExpectedGoals");
    validateExpectedGoals(awayExpectedGoals, "awayExpectedGoals");

    double[] home = poisson(homeExpectedGoals.doubleValue());
    double[] away = poisson(awayExpectedGoals.doubleValue());
    List<ScorelineProbability> scorelines = new ArrayList<>();
    BigDecimal totalMass = BigDecimal.ZERO;
    BigDecimal homeWinMass = BigDecimal.ZERO;
    BigDecimal drawMass = BigDecimal.ZERO;
    BigDecimal awayWinMass = BigDecimal.ZERO;

    for (int homeGoals = 0; homeGoals <= MAX_GOALS; homeGoals++) {
      for (int awayGoals = 0; awayGoals <= MAX_GOALS; awayGoals++) {
        BigDecimal mass =
            BigDecimal.valueOf(home[homeGoals])
                .multiply(BigDecimal.valueOf(away[awayGoals]));
        totalMass = totalMass.add(mass);
        if (homeGoals > awayGoals) {
          homeWinMass = homeWinMass.add(mass);
        } else if (homeGoals == awayGoals) {
          drawMass = drawMass.add(mass);
        } else {
          awayWinMass = awayWinMass.add(mass);
        }
        scorelines.add(new ScorelineProbability(homeGoals, awayGoals, mass));
      }
    }

    BigDecimal denominator = totalMass;
    List<ScorelineProbability> normalized =
        new ArrayList<>(
            scorelines.stream()
                .map(
                    item ->
                        new ScorelineProbability(
                            item.homeGoals(),
                            item.awayGoals(),
                            item.probability().divide(denominator, SCALE, RoundingMode.HALF_UP)))
                .sorted(
                    Comparator.comparing(ScorelineProbability::probability)
                        .reversed()
                        .thenComparingInt(ScorelineProbability::homeGoals)
                        .thenComparingInt(ScorelineProbability::awayGoals))
                .toList());
    BigDecimal roundedMass =
        normalized.stream()
            .map(ScorelineProbability::probability)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
    ScorelineProbability mostLikely = normalized.get(0);
    normalized.set(
        0,
        new ScorelineProbability(
            mostLikely.homeGoals(),
            mostLikely.awayGoals(),
            mostLikely.probability().add(ONE.subtract(roundedMass))));

    BigDecimal homeWin = normalize(homeWinMass, denominator);
    BigDecimal draw = normalize(drawMass, denominator);
    BigDecimal awayWin =
        ONE.subtract(homeWin).subtract(draw).setScale(SCALE, RoundingMode.HALF_UP);
    BigDecimal entropy =
        normalized.stream()
            .map(ScorelineProbability::probability)
            .filter(value -> value.signum() > 0)
            .map(value -> value.multiply(BigDecimal.valueOf(-Math.log(value.doubleValue()))))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(6, RoundingMode.HALF_UP);

    return new ScorelineDistribution(
        homeExpectedGoals.setScale(6, RoundingMode.HALF_UP),
        awayExpectedGoals.setScale(6, RoundingMode.HALF_UP),
        homeWin,
        draw,
        awayWin,
        entropy,
        normalized,
        normalized.stream().limit(5).toList());
  }

  private double[] poisson(double lambda) {
    double[] values = new double[MAX_GOALS + 1];
    values[0] = Math.exp(-lambda);
    for (int goals = 1; goals <= MAX_GOALS; goals++) {
      values[goals] = values[goals - 1] * lambda / goals;
    }
    return values;
  }

  private BigDecimal normalize(BigDecimal value, BigDecimal total) {
    return value.divide(total, SCALE, RoundingMode.HALF_UP);
  }

  private void validateExpectedGoals(BigDecimal value, String field) {
    if (value == null || value.signum() < 0 || value.compareTo(BigDecimal.valueOf(15)) > 0) {
      throw new IllegalArgumentException(field + " must be between 0 and 15");
    }
  }

  public record ScorelineProbability(int homeGoals, int awayGoals, BigDecimal probability) {}

  public record ScorelineDistribution(
      BigDecimal homeExpectedGoals,
      BigDecimal awayExpectedGoals,
      BigDecimal homeWinProbability,
      BigDecimal drawProbability,
      BigDecimal awayWinProbability,
      BigDecimal scorelineEntropy,
      List<ScorelineProbability> scorelines,
      List<ScorelineProbability> mostLikelyScorelines) {}
}
