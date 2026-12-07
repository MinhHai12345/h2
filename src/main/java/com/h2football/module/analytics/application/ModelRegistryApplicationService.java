package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ModelRegistryApplicationService {
  private final ModelRegistryEntryRepository registry;
  private final ModelEvaluationApplicationService evaluation;
  private final AnalyticsModelStrategyResolver strategyResolver;
  private final Clock clock;

  public ModelRegistryApplicationService(
      ModelRegistryEntryRepository registry,
      ModelEvaluationApplicationService evaluation,
      AnalyticsModelStrategyResolver strategyResolver,
      Clock clock) {
    this.registry = registry;
    this.evaluation = evaluation;
    this.strategyResolver = strategyResolver;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<ModelRegistryEntry> findByProvider(Provider provider) {
    validateProvider(provider);
    return registry.findAllByProviderOrderByStatusAscModelVersionAsc(provider);
  }

  public ModelRegistryEntry registerChallenger(
      Provider provider, String modelVersion, String description) {
    validateProvider(provider);
    if (modelVersion == null || modelVersion.isBlank()) {
      throw new IllegalArgumentException("modelVersion is required");
    }
    if (registry.findByProviderAndModelVersion(provider, modelVersion.trim()).isPresent()) {
      throw new IllegalArgumentException("Model version is already registered for this provider");
    }
    return registry.save(new ModelRegistryEntry(provider, modelVersion, description));
  }

  public ModelPromotionResult promote(
      Provider provider, String modelVersion, Long seasonId, int minimumSampleSize) {
    validateProvider(provider);
    if (modelVersion == null || modelVersion.isBlank()) {
      throw new IllegalArgumentException("modelVersion is required");
    }
    List<ModelRegistryEntry> lockedEntries = registry.findAllByProviderForUpdate(provider);
    ModelRegistryEntry challenger = lockedEntries.stream()
        .filter(entry -> entry.getModelVersion().equals(modelVersion.trim()))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Registered model version was not found"));
    strategyResolver.requireAvailable(challenger.getModelVersion());
    if (challenger.getStatus() != ModelRegistryStatus.CHALLENGER) {
      throw new IllegalStateException("Only a challenger can be promoted");
    }

    var comparison = evaluation.compareSeasonModels(seasonId, provider, minimumSampleSize);
    if (!comparison.selectionEligible()) {
      throw new IllegalStateException("Model promotion is blocked: " + comparison.reason());
    }
    var candidate = comparison.models().stream()
        .filter(item -> item.modelVersion().equals(challenger.getModelVersion()))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("Challenger has no evaluated comparison data"));
    if (candidate.brierRank() == null || candidate.brierRank() != 1
        || candidate.logLossRank() == null || candidate.logLossRank() != 1
        || candidate.goalMaeRank() == null || candidate.goalMaeRank() != 1
        || candidate.poissonLogLossRank() == null || candidate.poissonLogLossRank() != 1) {
      throw new IllegalStateException(
          "Model promotion requires rank 1 for Brier, Log Loss, goal MAE and Poisson Log Loss");
    }

    Instant now = Instant.now(clock);
    lockedEntries.stream()
        .filter(entry -> entry.getStatus() == ModelRegistryStatus.CHAMPION)
        .findFirst()
        .ifPresent(current -> current.retire(now));
    challenger.promote(now);
    registry.save(challenger);
    return new ModelPromotionResult(challenger.getModelVersion(), provider,
        ModelRegistryStatus.CHAMPION, comparison.commonMatchSampleSize(), now);
  }

  private void validateProvider(Provider provider) {
    if (provider == null) throw new IllegalArgumentException("provider is required");
  }

  public record ModelPromotionResult(
      String modelVersion, Provider provider, ModelRegistryStatus status,
      int evaluatedMatchSampleSize, Instant promotedAt) {}
}
