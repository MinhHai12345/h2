package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ModelRegistryApplicationService;
import com.h2football.module.analytics.domain.model.ModelActivationHistory;
import com.h2football.module.analytics.domain.model.ModelRegistryEntry;
import com.h2football.module.identity.domain.model.Provider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/model-registry")
public class ModelRegistryController {
  private final ModelRegistryApplicationService registry;

  @Value("${app.ingestion.operations.api-key:}")
  private String configuredApiKey;

  public ModelRegistryController(ModelRegistryApplicationService registry) {
    this.registry = registry;
  }

  @GetMapping("/{provider}")
  public List<ModelRegistryEntry> find(@PathVariable Provider provider) {
    return registry.findByProvider(provider);
  }

  @GetMapping("/{provider}/activation-history")
  public List<ModelActivationHistory> activationHistory(@PathVariable Provider provider) {
    return registry.findActivationHistory(provider);
  }

  @GetMapping("/{provider}/challengers/{modelVersion}/readiness")
  public ModelRegistryApplicationService.ModelPromotionReadiness promotionReadiness(
      @PathVariable Provider provider,
      @PathVariable String modelVersion,
      @RequestParam Long seasonId,
      @RequestParam(defaultValue = "30") int minimumSampleSize) {
    return registry.assessPromotionReadiness(provider, modelVersion, seasonId, minimumSampleSize);
  }

  @PostMapping("/{provider}/challengers")
  public ResponseEntity<?> register(
      @PathVariable Provider provider,
      @RequestBody RegisterChallengerRequest request,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String apiKey) {
    ResponseEntity<Void> authorization = authorize(apiKey);
    if (authorization != null) return ResponseEntity.status(authorization.getStatusCode()).build();
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(registry.registerChallenger(provider, request.modelVersion(), request.description()));
  }

  @PostMapping("/{provider}/challengers/{modelVersion}/promote")
  public ResponseEntity<?> promote(
      @PathVariable Provider provider,
      @PathVariable String modelVersion,
      @RequestParam Long seasonId,
      @RequestParam(defaultValue = "30") int minimumSampleSize,
      @RequestParam(defaultValue = "operator-unspecified") String actor,
      @RequestParam(defaultValue = "Promotion passed the configured model comparison criteria") String reason,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String apiKey) {
    ResponseEntity<Void> authorization = authorize(apiKey);
    if (authorization != null) return ResponseEntity.status(authorization.getStatusCode()).build();
    return ResponseEntity.ok(registry.promote(
        provider, modelVersion, seasonId, minimumSampleSize, actor, reason));
  }

  @PostMapping("/{provider}/rollback")
  public ResponseEntity<?> rollback(
      @PathVariable Provider provider,
      @RequestBody RollbackRequest request,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String apiKey) {
    ResponseEntity<Void> authorization = authorize(apiKey);
    if (authorization != null) return ResponseEntity.status(authorization.getStatusCode()).build();
    return ResponseEntity.ok(registry.rollback(provider, request.targetModelVersion(),
        request.expectedCurrentModelVersion(), request.actor(), request.reason()));
  }

  private ResponseEntity<Void> authorize(String suppliedApiKey) {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
    }
    if (suppliedApiKey == null || !MessageDigest.isEqual(
        configuredApiKey.getBytes(StandardCharsets.UTF_8),
        suppliedApiKey.getBytes(StandardCharsets.UTF_8))) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
    }
    return null;
  }

  public record RegisterChallengerRequest(String modelVersion, String description) {}
  public record RollbackRequest(
      String targetModelVersion, String expectedCurrentModelVersion, String actor, String reason) {}
}
