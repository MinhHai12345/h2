package com.h2football.module.analytics.api;
import com.h2football.module.analytics.domain.model.ModelArtifact;
import com.h2football.module.analytics.domain.repository.ModelArtifactRepository;
import com.h2football.module.analytics.domain.repository.ModelRegistryEntryRepository;
import com.h2football.module.analytics.domain.model.ModelRegistryStatus;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/model-governance/artifacts")
public class ModelArtifactController {
  private final ModelArtifactRepository artifacts;
  private final ModelRegistryEntryRepository registry;
  private final Clock clock;
  public ModelArtifactController(ModelArtifactRepository artifacts,ModelRegistryEntryRepository registry,Clock clock){this.artifacts=artifacts;this.registry=registry;this.clock=clock;}
  @GetMapping public List<ModelArtifact> list(@RequestParam Provider provider){return artifacts.findAllByProviderOrderByRegisteredAtDesc(provider);}
  @PostMapping public ResponseEntity<ModelArtifact> register(@RequestBody ArtifactRequest r){
    if(r.provider()==null||r.modelVersion()==null||r.modelVersion().isBlank())throw new IllegalArgumentException("provider and modelVersion are required");
    var entry=registry.findByProviderAndModelVersion(r.provider(),r.modelVersion().trim()).orElseThrow(()->new IllegalArgumentException("Register the model version as a challenger before attaching an artifact"));
    if(entry.getStatus()!=ModelRegistryStatus.CHALLENGER)throw new IllegalStateException("Artifacts can only be attached to challenger versions");
    if(artifacts.findByProviderAndModelVersion(r.provider(),r.modelVersion().trim()).isPresent())throw new IllegalArgumentException("Model artifacts are immutable and already registered");
    var artifact=artifacts.save(new ModelArtifact(r.provider(),r.modelVersion(),r.artifactUri(),r.sha256(),r.frameworkName(),r.runtimeVersion(),r.registeredBy(),Instant.now(clock)));
    return ResponseEntity.status(HttpStatus.CREATED).body(artifact);
  }
  public record ArtifactRequest(Provider provider,String modelVersion,String artifactUri,String sha256,String frameworkName,String runtimeVersion,String registeredBy){}
}
