package com.h2football.module.analytics.application;
import com.h2football.module.analytics.domain.model.ModelArtifact;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.analytics.domain.repository.ModelArtifactRepository;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@Transactional
public class ModelArtifactApplicationService {
  private final ModelArtifactRepository artifacts;
  private final ModelRegistryEntryRepository registry;
  private final Clock clock;
  public ModelArtifactApplicationService(ModelArtifactRepository artifacts,ModelRegistryEntryRepository registry,Clock clock){this.artifacts=artifacts;this.registry=registry;this.clock=clock;}
  @Transactional(readOnly=true) public List<ModelArtifact> list(Provider provider){
    if(provider==null)throw new IllegalArgumentException("provider is required");
    return artifacts.findAllByProviderOrderByRegisteredAtDesc(provider);
  }
  public ModelArtifact register(Provider provider,String version,String uri,String sha256,String framework,String runtime,String actor){
    if(provider==null||version==null||version.isBlank())throw new IllegalArgumentException("provider and modelVersion are required");
    var entry=registry.findByProviderAndModelVersion(provider,version.trim()).orElseThrow(()->new IllegalArgumentException("Register the model version as a challenger before attaching an artifact"));
    if(entry.getStatus()!=ModelRegistryStatus.CHALLENGER)throw new IllegalStateException("Artifacts can only be attached to challenger versions");
    if(artifacts.findByProviderAndModelVersion(provider,version.trim()).isPresent())throw new IllegalArgumentException("Model artifacts are immutable and already registered");
    return artifacts.save(new ModelArtifact(provider,version,uri,sha256,framework,runtime,actor,Instant.now(clock)));
  }
}
