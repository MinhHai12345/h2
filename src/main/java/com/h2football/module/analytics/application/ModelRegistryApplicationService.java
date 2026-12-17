package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelActivationAction;
import com.h2football.module.analytics.domain.model.ModelActivationHistory;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelActivationHistoryRepository;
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
  private final ModelActivationHistoryRepository activationHistory;
  private final ModelEvaluationApplicationService evaluation;
  private final AnalyticsModelStrategyResolver strategyResolver;
  private final Clock clock;

  public ModelRegistryApplicationService(
      ModelRegistryEntryRepository registry,
      ModelActivationHistoryRepository activationHistory,
      ModelEvaluationApplicationService evaluation,
      AnalyticsModelStrategyResolver strategyResolver,
      Clock clock) {
    this.registry = registry;
    this.activationHistory = activationHistory;
    this.evaluation = evaluation;
    this.strategyResolver = strategyResolver;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public List<ModelRegistryEntry> findByProvider(Provider provider) {
    validateProvider(provider);
    return registry.findAllByProviderOrderByStatusAscModelVersionAsc(provider);
  }

  @Transactional(readOnly = true)
  public List<ModelActivationHistory> findActivationHistory(Provider provider) {
    validateProvider(provider);
    return activationHistory.findAllByProviderOrderByActivatedAtDescIdDesc(provider);
  }

  @Transactional(readOnly = true)
  public ModelPromotionReadiness assessPromotionReadiness(
      Provider provider, String modelVersion, Long seasonId, int minimumSampleSize) {
    validateProvider(provider);
    if (modelVersion == null || modelVersion.isBlank()) {
      throw new IllegalArgumentException("modelVersion is required");
    }
    if (seasonId == null || seasonId <= 0) {
      throw new IllegalArgumentException("Positive seasonId is required");
    }
    if (minimumSampleSize < 1 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 1 and 10000");
    }
    return assessPromotionReadiness(
        provider, modelVersion, seasonId, minimumSampleSize,
        registry.findAllByProviderOrderByStatusAscModelVersionAsc(provider));
  }

  private ModelPromotionReadiness assessPromotionReadiness(
      Provider provider,
      String modelVersion,
      Long seasonId,
      int minimumSampleSize,
      List<ModelRegistryEntry> entries) {
    String normalizedVersion = modelVersion.trim();
    String championVersion = entries.stream()
        .filter(entry -> entry.getStatus() == ModelRegistryStatus.CHAMPION)
        .map(ModelRegistryEntry::getModelVersion)
        .findFirst()
        .orElse(null);
    ModelRegistryEntry challenger = entries.stream()
        .filter(entry -> entry.getModelVersion().equals(normalizedVersion))
        .findFirst()
        .orElse(null);
    List<String> blockers = new java.util.ArrayList<>();
    if (challenger == null) {
      blockers.add("Model version is not registered");
      return new ModelPromotionReadiness(
          provider, normalizedVersion, seasonId, minimumSampleSize, championVersion,
          0, false, List.copyOf(blockers), null, null);
    }
    if (challenger.getStatus() != ModelRegistryStatus.CHALLENGER) {
      blockers.add("Only a registered Challenger can be promoted");
    }
    try {
      strategyResolver.requireAvailable(normalizedVersion);
    } catch (ModelStrategyNotFoundException exception) {
      blockers.add(exception.getMessage());
    }
    if (!blockers.isEmpty()) {
      return new ModelPromotionReadiness(
          provider, normalizedVersion, seasonId, minimumSampleSize, championVersion,
          0, false, List.copyOf(blockers), null, null);
    }

    ModelEvaluationApplicationService.ModelComparisonReport comparison =
        evaluation.compareSeasonModels(provider == null ? null : seasonId, provider, minimumSampleSize);
    if (!comparison.selectionEligible()) {
      blockers.add(comparison.reason() == null
          ? "The common evaluated sample is not eligible"
          : comparison.reason());
    }
    ModelEvaluationApplicationService.ModelComparison candidate = comparison.models().stream()
        .filter(item -> item.modelVersion().equals(normalizedVersion))
        .findFirst()
        .orElse(null);
    if (candidate == null) {
      blockers.add("Challenger has no evaluated comparison data");
    } else {
      requireTopRank(blockers, "Brier Score", candidate.brierRank());
      requireTopRank(blockers, "Log Loss", candidate.logLossRank());
      requireTopRank(blockers, "Expected Goals MAE", candidate.goalMaeRank());
      requireTopRank(blockers, "Poisson Goal Log Loss", candidate.poissonLogLossRank());
      if (candidate.goalMetricSampleSize() < minimumSampleSize) {
        blockers.add("Expected-goals metrics do not meet the minimum sample size");
      }
    }
    return new ModelPromotionReadiness(
        provider, normalizedVersion, seasonId, minimumSampleSize, championVersion,
        comparison.commonMatchSampleSize(), blockers.isEmpty(), List.copyOf(blockers),
        candidate, comparison);
  }

  private void requireTopRank(List<String> blockers, String metric, Integer rank) {
    if (rank == null || rank != 1) {
      blockers.add(metric + " must have rank 1 on the common evaluated sample");
    }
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
    return promote(provider, modelVersion, seasonId, minimumSampleSize,
        "operator-unspecified", "Promotion passed the configured model comparison criteria");
  }

  public ModelPromotionResult promote(Provider provider, String modelVersion, Long seasonId,
      int minimumSampleSize, String actor, String reason) {
    validateAudit(actor, reason);
    validateProvider(provider);
    if (modelVersion == null || modelVersion.isBlank()) {
      throw new IllegalArgumentException("modelVersion is required");
    }
    List<ModelRegistryEntry> lockedEntries = registry.findAllByProviderForUpdate(provider);
    ModelRegistryEntry challenger = lockedEntries.stream()
        .filter(entry -> entry.getModelVersion().equals(modelVersion.trim()))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Registered model version was not found"));
    ModelPromotionReadiness readiness =
        assessPromotionReadiness(provider, modelVersion, seasonId, minimumSampleSize, lockedEntries);
    if (!readiness.ready()) {
      throw new IllegalStateException(
          "Model promotion is blocked: " + String.join("; ", readiness.blockers()));
    }
    var comparison = readiness.comparisonReport();

    Instant now = Instant.now(clock);
    String previousVersion = retireCurrentChampion(lockedEntries, now);
    challenger.promote(now);
    registry.save(challenger);
    activationHistory.save(new ModelActivationHistory(provider, previousVersion,
        challenger.getModelVersion(), ModelActivationAction.PROMOTE, actor, reason,
        seasonId, comparison.commonMatchSampleSize(), now));
    return new ModelPromotionResult(challenger.getModelVersion(), provider,
        ModelRegistryStatus.CHAMPION, comparison.commonMatchSampleSize(), now);
  }

  public ModelRollbackResult rollback(Provider provider, String targetModelVersion,
      String expectedCurrentModelVersion, String actor, String reason) {
    validateProvider(provider);
    validateAudit(actor, reason);
    if (targetModelVersion == null || targetModelVersion.isBlank()
        || expectedCurrentModelVersion == null || expectedCurrentModelVersion.isBlank()) {
      throw new IllegalArgumentException("targetModelVersion and expectedCurrentModelVersion are required");
    }

    List<ModelRegistryEntry> lockedEntries = registry.findAllByProviderForUpdate(provider);
    ModelRegistryEntry current = lockedEntries.stream()
        .filter(entry -> entry.getStatus() == ModelRegistryStatus.CHAMPION)
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("No current Champion is registered"));
    if (!current.getModelVersion().equals(expectedCurrentModelVersion.trim())) {
      throw new IllegalStateException("Current Champion changed; refresh registry before rollback");
    }
    ModelRegistryEntry target = lockedEntries.stream()
        .filter(entry -> entry.getModelVersion().equals(targetModelVersion.trim()))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Rollback target model version was not found"));
    if (target.getStatus() != ModelRegistryStatus.RETIRED) {
      throw new IllegalStateException("Rollback target must be a retired model version");
    }
    strategyResolver.requireAvailable(target.getModelVersion());

    Instant now = Instant.now(clock);
    String previousVersion = current.getModelVersion();
    current.retire(now);
    target.restoreAsChampion(now);
    registry.saveAll(List.of(current, target));
    activationHistory.save(new ModelActivationHistory(provider, previousVersion,
        target.getModelVersion(), ModelActivationAction.ROLLBACK, actor, reason,
        null, null, now));
    return new ModelRollbackResult(provider, previousVersion, target.getModelVersion(),
        ModelRegistryStatus.CHAMPION, now);
  }

  private String retireCurrentChampion(List<ModelRegistryEntry> entries, Instant now) {
    List<ModelRegistryEntry> champions = entries.stream()
        .filter(entry -> entry.getStatus() == ModelRegistryStatus.CHAMPION).toList();
    if (champions.size() > 1) {
      throw new IllegalStateException("Multiple Champions are registered for this provider");
    }
    if (champions.isEmpty()) return null;
    ModelRegistryEntry current = champions.get(0);
    current.retire(now);
    return current.getModelVersion();
  }

  private void validateAudit(String actor, String reason) {
    if (actor == null || actor.isBlank() || actor.trim().length() > 100) {
      throw new IllegalArgumentException("actor must contain 1 to 100 characters");
    }
    if (reason == null || reason.isBlank() || reason.trim().length() > 1000) {
      throw new IllegalArgumentException("reason must contain 1 to 1000 characters");
    }
  }

  private void validateProvider(Provider provider) {
    if (provider == null) throw new IllegalArgumentException("provider is required");
  }

  public record ModelPromotionReadiness(
      Provider provider,
      String modelVersion,
      Long seasonId,
      int minimumSampleSize,
      String currentChampionVersion,
      int commonMatchSampleSize,
      boolean ready,
      List<String> blockers,
      ModelEvaluationApplicationService.ModelComparison candidateComparison,
      ModelEvaluationApplicationService.ModelComparisonReport comparisonReport) {}

  public record ModelPromotionResult(
      String modelVersion, Provider provider, ModelRegistryStatus status,
      int evaluatedMatchSampleSize, Instant promotedAt) {}

  public record ModelRollbackResult(
      Provider provider, String previousModelVersion, String activeModelVersion,
      ModelRegistryStatus status, Instant activatedAt) {}
}
