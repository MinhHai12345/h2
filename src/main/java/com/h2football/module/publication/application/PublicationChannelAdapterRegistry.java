package com.h2football.module.publication.application;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PublicationChannelAdapterRegistry {
  private final Map<PublicationPlatform, PublicationChannelAdapter> adapters;

  public PublicationChannelAdapterRegistry(List<PublicationChannelAdapter> candidates) {
    Map<PublicationPlatform, PublicationChannelAdapter> indexed =
        new EnumMap<>(PublicationPlatform.class);
    for (PublicationChannelAdapter adapter : candidates) {
      if (indexed.putIfAbsent(adapter.platform(), adapter) != null) {
        throw new IllegalStateException("Duplicate publication adapter for " + adapter.platform());
      }
    }
    this.adapters = Map.copyOf(indexed);
  }

  public PublicationChannelAdapter require(PublicationPlatform platform) {
    PublicationChannelAdapter adapter = adapters.get(platform);
    if (adapter == null)
      throw new IllegalArgumentException("No adapter registered for " + platform);
    return adapter;
  }

  public Map<PublicationPlatform, Boolean> capabilities() {
    Map<PublicationPlatform, Boolean> result = new EnumMap<>(PublicationPlatform.class);
    for (PublicationPlatform platform : PublicationPlatform.values()) {
      PublicationChannelAdapter adapter = adapters.get(platform);
      result.put(platform, adapter != null && adapter.isConfigured());
    }
    return Map.copyOf(result);
  }
}
