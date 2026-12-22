package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AnalyticsModelStrategyResolver {
  private final ModelRegistryEntryRepository registry;
  private final Map<String, AnalyticsModelStrategy> strategies;

  public AnalyticsModelStrategyResolver(
      ModelRegistryEntryRepository registry, List<AnalyticsModelStrategy> strategies) {
    this.registry = registry;
    this.strategies =
        strategies.stream()
            .collect(
                Collectors.toUnmodifiableMap(
                    AnalyticsModelStrategy::modelVersion, Function.identity()));
  }

  @Transactional(readOnly = true)
  public AnalyticsModelStrategy resolve(Provider provider) {
    if (provider == null) throw new IllegalArgumentException("provider is required");
    String selectedVersion =
        registry
            .findFirstByProviderAndStatus(provider, ModelRegistryStatus.CHAMPION)
            .map(entry -> entry.getModelVersion())
            .orElse(PoissonEmaPlayerImpactModelStrategy.MODEL_VERSION);
    return requireAvailable(selectedVersion);
  }

  public AnalyticsModelStrategy requireAvailable(String modelVersion) {
    AnalyticsModelStrategy strategy = strategies.get(modelVersion);
    if (strategy == null) {
      throw new ModelStrategyNotFoundException(modelVersion);
    }
    return strategy;
  }
}
