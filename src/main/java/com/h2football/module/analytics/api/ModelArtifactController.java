package com.h2football.module.analytics.api;
import com.h2football.module.analytics.application.ModelArtifactApplicationService;
import com.h2football.module.analytics.domain.model.ModelArtifact;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/v1/model-governance/artifacts")
public class ModelArtifactController {
  private final ModelArtifactApplicationService artifacts;
  public ModelArtifactController(ModelArtifactApplicationService artifacts){this.artifacts=artifacts;}
  @GetMapping public List<ModelArtifact> list(@RequestParam Provider provider){return artifacts.list(provider);}
  @PostMapping public ResponseEntity<ModelArtifact> register(@RequestBody ArtifactRequest r){
    return ResponseEntity.status(HttpStatus.CREATED).body(artifacts.register(r.provider(),r.modelVersion(),r.artifactUri(),r.sha256(),r.frameworkName(),r.runtimeVersion(),r.registeredBy()));
  }
  public record ArtifactRequest(Provider provider,String modelVersion,String artifactUri,String sha256,String frameworkName,String runtimeVersion,String registeredBy){}
}
