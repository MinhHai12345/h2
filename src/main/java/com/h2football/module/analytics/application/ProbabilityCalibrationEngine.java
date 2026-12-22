package com.h2football.module.analytics.application;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Component;

/** Multiclass one-vs-rest probability calibration with post-fit normalization. */
@Component
public class ProbabilityCalibrationEngine {
  private static final double EPSILON = 1.0e-9;
  private static final int ITERATIONS = 2000;
  private static final double LEARNING_RATE = 0.05;

  public enum Method { ISOTONIC, PLATT }

  public record Observation(double home, double draw, double away, String actualOutcome) {
    public Observation {
      if (!valid(home) || !valid(draw) || !valid(away)
          || Math.abs(home + draw + away - 1.0) > 1.0e-6
          || !List.of("HOME", "DRAW", "AWAY").contains(actualOutcome)) {
        throw new IllegalArgumentException("A valid probability vector and outcome are required");
      }
    }
    private static boolean valid(double value) {
      return Double.isFinite(value) && value >= 0.0 && value <= 1.0;
    }
    double probability(int index) { return index == 0 ? home : index == 1 ? draw : away; }
    boolean positive(int index) { return actualOutcome.equals(index == 0 ? "HOME" : index == 1 ? "DRAW" : "AWAY"); }
  }

  public record Knot(double upperBound, double value) {}
  public record BinaryModel(double intercept, double slope, List<Knot> knots) {}
  public record FittedModel(Method method, List<BinaryModel> classes) {}
  public record Metrics(double brierScore, double logLoss, double expectedCalibrationError) {}
  public record Evaluation(int sampleSize, Metrics before, Metrics after) {}

  public FittedModel fit(List<Observation> observations, Method method, int minimumSampleSize) {
    if (observations == null || method == null || minimumSampleSize < 2
        || observations.size() < minimumSampleSize) {
      throw new IllegalArgumentException("Insufficient training observations or invalid method");
    }
    List<BinaryModel> models = new ArrayList<>();
    for (int outcome = 0; outcome < 3; outcome++) {
      final int index = outcome;
      models.add(method == Method.ISOTONIC
          ? fitIsotonic(observations, index)
          : fitPlatt(observations, index));
    }
    return new FittedModel(method, List.copyOf(models));
  }

  public double[] apply(FittedModel model, Observation observation) {
    if (model == null || observation == null || model.classes().size() != 3) {
      throw new IllegalArgumentException("A fitted three-class calibration model is required");
    }
    double[] result = new double[3];
    double total = 0.0;
    for (int i = 0; i < 3; i++) {
      BinaryModel binary = model.classes().get(i);
      double raw = observation.probability(i);
      double calibrated = model.method() == Method.ISOTONIC
          ? isotonic(raw, binary.knots())
          : sigmoid(binary.intercept() + binary.slope() * logit(raw));
      result[i] = Math.max(EPSILON, Math.min(1.0, calibrated));
      total += result[i];
    }
    for (int i = 0; i < 3; i++) result[i] /= total;
    return result;
  }

  public Evaluation evaluate(List<Observation> observations, FittedModel model) {
    if (observations == null || observations.isEmpty()) {
      throw new IllegalArgumentException("Evaluation observations are required");
    }
    List<double[]> original = observations.stream()
        .map(o -> new double[] {o.home(), o.draw(), o.away()}).toList();
    List<double[]> adjusted = observations.stream().map(o -> apply(model, o)).toList();
    return new Evaluation(observations.size(), metrics(observations, original),
        metrics(observations, adjusted));
  }

  private BinaryModel fitIsotonic(List<Observation> data, int index) {
    record Block(double max, double sum, int count) {}
    List<Observation> sorted = data.stream()
        .sorted(Comparator.comparingDouble(o -> o.probability(index))).toList();
    List<Block> blocks = new ArrayList<>();
    for (Observation item : sorted) {
      blocks.add(new Block(item.probability(index), item.positive(index) ? 1.0 : 0.0, 1));
      while (blocks.size() > 1) {
        int n = blocks.size();
        Block left = blocks.get(n - 2), right = blocks.get(n - 1);
        if (left.sum() / left.count() <= right.sum() / right.count()) break;
        blocks.set(n - 2, new Block(right.max(), left.sum() + right.sum(),
            left.count() + right.count()));
        blocks.remove(n - 1);
      }
    }
    List<Knot> knots = blocks.stream()
        .map(b -> new Knot(b.max(), b.sum() / b.count())).toList();
    return new BinaryModel(0.0, 1.0, knots);
  }

  private BinaryModel fitPlatt(List<Observation> data, int index) {
    double intercept = 0.0, slope = 1.0;
    for (int iteration = 0; iteration < ITERATIONS; iteration++) {
      double gradientA = 0.0, gradientB = 0.0;
      for (Observation item : data) {
        double x = logit(item.probability(index));
        double error = sigmoid(intercept + slope * x) - (item.positive(index) ? 1.0 : 0.0);
        gradientA += error;
        gradientB += error * x;
      }
      double rate = LEARNING_RATE / Math.sqrt(1.0 + iteration / 100.0);
      intercept -= rate * gradientA / data.size();
      slope -= rate * gradientB / data.size();
      intercept = Math.max(-20.0, Math.min(20.0, intercept));
      slope = Math.max(-20.0, Math.min(20.0, slope));
    }
    return new BinaryModel(intercept, slope, List.of());
  }

  private double isotonic(double value, List<Knot> knots) {
    for (Knot knot : knots) if (value <= knot.upperBound()) return knot.value();
    return knots.get(knots.size() - 1).value();
  }
  private double logit(double p) {
    double bounded = Math.max(EPSILON, Math.min(1.0 - EPSILON, p));
    return Math.log(bounded / (1.0 - bounded));
  }
  private double sigmoid(double value) {
    if (value >= 0) return 1.0 / (1.0 + Math.exp(-value));
    double exp = Math.exp(value);
    return exp / (1.0 + exp);
  }
  private Metrics metrics(List<Observation> observations, List<double[]> probabilities) {
    double brier = 0.0, logLoss = 0.0, confidence = 0.0;
    int correct = 0;
    int[] counts = new int[10];
    double[] confidenceSums = new double[10], accuracySums = new double[10];
    for (int row = 0; row < observations.size(); row++) {
      Observation observation = observations.get(row);
      double[] p = probabilities.get(row);
      int actual = observation.actualOutcome().equals("HOME") ? 0
          : observation.actualOutcome().equals("DRAW") ? 1 : 2;
      int predicted = p[0] >= p[1] && p[0] >= p[2] ? 0 : p[1] >= p[2] ? 1 : 2;
      for (int c = 0; c < 3; c++) brier += Math.pow(p[c] - (actual == c ? 1.0 : 0.0), 2);
      logLoss -= Math.log(Math.max(EPSILON, p[actual]));
      double max = Math.max(p[0], Math.max(p[1], p[2]));
      int bucket = Math.min(9, (int) (max * 10));
      counts[bucket]++;
      confidenceSums[bucket] += max;
      accuracySums[bucket] += predicted == actual ? 1.0 : 0.0;
      confidence += max;
      if (predicted == actual) correct++;
    }
    double ece = 0.0;
    for (int i = 0; i < 10; i++) if (counts[i] > 0) {
      ece += (double) counts[i] / observations.size()
          * Math.abs(confidenceSums[i] / counts[i] - accuracySums[i] / counts[i]);
    }
    int n = observations.size();
    return new Metrics(brier / n, logLoss / n, ece);
  }

  public String serialize(FittedModel model) {
    StringBuilder json = new StringBuilder("{\"method\":\"").append(model.method()).append("\",\"classes\":[");
    for (int i = 0; i < model.classes().size(); i++) {
      if (i > 0) json.append(',');
      BinaryModel binary = model.classes().get(i);
      json.append("{\"intercept\":").append(binary.intercept())
          .append(",\"slope\":").append(binary.slope()).append(",\"knots\":[");
      for (int j = 0; j < binary.knots().size(); j++) {
        if (j > 0) json.append(',');
        Knot knot = binary.knots().get(j);
        json.append("{\"upperBound\":").append(knot.upperBound())
            .append(",\"value\":").append(knot.value()).append('}');
      }
      json.append("]}");
    }
    return json.append("]}").toString();
  }
}
