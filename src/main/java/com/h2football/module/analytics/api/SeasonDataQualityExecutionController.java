package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.SeasonDataQualityExecutionApplicationService;
import com.h2football.module.analytics.application.SeasonDataQualityExecutionApplicationService.ExecutionResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics-data-quality/executions")
public class SeasonDataQualityExecutionController {
  private final SeasonDataQualityExecutionApplicationService executions;

  @Value("${app.ingestion.operations.api-key:}")
  private String configuredApiKey;

  public SeasonDataQualityExecutionController(
      SeasonDataQualityExecutionApplicationService executions) {
    this.executions = executions;
  }

  @GetMapping
  public ResponseEntity<?> findRecent(
      @RequestParam(required = false) Long seasonId,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null)
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    if (seasonId != null && seasonId <= 0) {
      return ResponseEntity.badRequest().body(Map.of("message", "seasonId must be positive"));
    }
    List<ExecutionResponse> result = executions.findRecent(seasonId);
    return ResponseEntity.ok(result);
  }

  @GetMapping("/{executionId}")
  public ResponseEntity<?> get(
      @PathVariable Long executionId,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null)
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    return ResponseEntity.ok(executions.get(executionId));
  }

  @PostMapping("/{executionId}/retry")
  public ResponseEntity<?> retry(
      @PathVariable Long executionId,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null)
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    return ResponseEntity.ok(executions.retry(executionId));
  }

  private ResponseEntity<Map<String, String>> authorize(String suppliedApiKey) {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(
              Map.of(
                  "message",
                  "Data quality execution operations are disabled: API key is not configured"));
    }
    if (suppliedApiKey == null
        || !MessageDigest.isEqual(
            configuredApiKey.getBytes(StandardCharsets.UTF_8),
            suppliedApiKey.getBytes(StandardCharsets.UTF_8))) {
      return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
          .body(Map.of("message", "Invalid ingestion admin key"));
    }
    return null;
  }
}
