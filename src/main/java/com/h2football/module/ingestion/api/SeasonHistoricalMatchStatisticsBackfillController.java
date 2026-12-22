package com.h2football.module.ingestion.api;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.ingestion.application.SeasonHistoricalMatchStatisticsBackfillApplicationService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SeasonHistoricalMatchStatisticsBackfillController {
  private final SeasonHistoricalMatchStatisticsBackfillApplicationService backfill;

  @Value("${app.ingestion.operations.api-key:}")
  private String configuredApiKey;

  public SeasonHistoricalMatchStatisticsBackfillController(
      SeasonHistoricalMatchStatisticsBackfillApplicationService backfill) {
    this.backfill = backfill;
  }

  @PostMapping("/api/v1/seasons/{seasonId}/match-statistics/backfill")
  public ResponseEntity<?> backfillSeason(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "true") boolean dryRun,
      @RequestParam(defaultValue = "200") int limit,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null) {
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    }
    return ResponseEntity.ok(backfill.backfill(seasonId, provider, limit, dryRun));
  }

  private ResponseEntity<Map<String, String>> authorize(String suppliedApiKey) {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(
              Map.of(
                  "message",
                  "Historical statistics backfill is disabled: API key is not configured"));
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
