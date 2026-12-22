package com.h2football.module.analytics.application;

import com.h2football.module.analytics.application.ProbabilityCalibrationEngine.*;
import com.h2football.module.analytics.domain.model.MatchPredictionSnapshot;
import com.h2football.module.analytics.domain.model.ModelCalibrationArtifact;
import com.h2football.module.analytics.domain.repository.MatchPredictionSnapshotRepository;
import com.h2football.module.analytics.domain.repository.ModelCalibrationArtifactRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ModelCalibrationApplicationService {
  private final MatchPredictionSnapshotRepository snapshots;
  private final ModelCalibrationArtifactRepository artifacts;
  private final ProbabilityCalibrationEngine engine;
  private final Clock clock;

  public ModelCalibrationApplicationService(MatchPredictionSnapshotRepository snapshots,
      ModelCalibrationArtifactRepository artifacts, ProbabilityCalibrationEngine engine, Clock clock) {
    this.snapshots = snapshots; this.artifacts = artifacts; this.engine = engine; this.clock = clock;
  }

  public CalibrationReport fit(Long seasonId, Provider provider, String modelVersion,
      Method method, double trainingRatio, int minimumSampleSize) {
    if (seasonId == null || seasonId < 1 || provider == null || modelVersion == null
        || modelVersion.isBlank() || method == null || !Double.isFinite(trainingRatio)
        || trainingRatio < 0.5 || trainingRatio > 0.9
        || minimumSampleSize < 2 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("Invalid calibration configuration");
    }
    List<MatchPredictionSnapshot> evaluated = snapshots
        .findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAscComputedAtAsc(seasonId, provider)
        .stream().filter(s -> s.isEvaluated() && s.getMatch() != null
            && s.getMatch().getKickoffAt() != null
            && s.getComputedAt().isBefore(s.getMatch().getKickoffAt())
            && modelVersion.equals(s.getModelVersion()))
        .collect(java.util.stream.Collectors.toMap(s -> s.getMatch().getId(), s -> s,
            (a, b) -> a.getComputedAt().isAfter(b.getComputedAt()) ? a : b))
        .values().stream().sorted(Comparator.comparing(s -> s.getMatch().getKickoffAt())).toList();

    int trainingCount = (int) Math.floor(evaluated.size() * trainingRatio);
    List<MatchPredictionSnapshot> training = evaluated.subList(0, trainingCount);
    List<MatchPredictionSnapshot> holdout = evaluated.subList(trainingCount, evaluated.size());
    if (training.size() < minimumSampleSize || holdout.size() < minimumSampleSize) {
      throw new IllegalStateException("Training and later holdout periods must both meet minimumSampleSize");
    }
    List<Observation> trainingData = training.stream().map(ModelCalibrationApplicationService::observation).toList();
    List<Observation> holdoutData = holdout.stream().map(ModelCalibrationApplicationService::observation).toList();
    FittedModel fitted = engine.fit(trainingData, method, minimumSampleSize);
    Evaluation evaluation = engine.evaluate(holdoutData, fitted);
    Instant now = Instant.now(clock);
    Instant cutoff = training.get(training.size() - 1).getMatch().getKickoffAt();
    String version = method.name().toLowerCase(Locale.ROOT) + "-" + now.toEpochMilli()
        + "-" + UUID.randomUUID().toString().substring(0, 8);
    ModelCalibrationArtifact artifact = artifacts.save(new ModelCalibrationArtifact(provider,
        modelVersion, version, method.name(), engine.serialize(fitted), training.size(),
        cutoff, now));
    return new CalibrationReport(artifact.getId(), provider, modelVersion, version, method,
        training.size(), holdout.size(), cutoff, evaluation.before(), evaluation.after(),
        "STORED_NOT_ACTIVATED");
  }

  @Transactional(readOnly = true)
  public List<ModelCalibrationArtifact> list(Provider provider, String modelVersion) {
    if (provider == null || modelVersion == null || modelVersion.isBlank()) {
      throw new IllegalArgumentException("provider and modelVersion are required");
    }
    return artifacts.findAllByProviderAndModelVersionOrderByRegisteredAtDesc(provider, modelVersion);
  }

  private static Observation observation(MatchPredictionSnapshot snapshot) {
    return new Observation(snapshot.getHomeWinProbability().doubleValue(),
        snapshot.getDrawProbability().doubleValue(), snapshot.getAwayWinProbability().doubleValue(),
        snapshot.getActualOutcome());
  }

  public record CalibrationReport(Long artifactId, Provider provider, String modelVersion,
      String calibrationVersion, Method method, int trainingSampleSize, int holdoutSampleSize,
      Instant trainingCutoffAt, Metrics before, Metrics after, String activationStatus) {}
}
