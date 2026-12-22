package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.SeasonDataQualitySnapshotApplicationService;
import com.h2football.module.analytics.application.SeasonDataQualitySnapshotApplicationService.HistoryReport;
import com.h2football.module.identity.domain.model.Provider;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/analytics-data-quality/snapshots")
public class SeasonDataQualitySnapshotController {
  private final SeasonDataQualitySnapshotApplicationService snapshots;

  @Value("${app.ingestion.operations.api-key:}")
  private String configuredApiKey;

  public SeasonDataQualitySnapshotController(
      SeasonDataQualitySnapshotApplicationService snapshots) {
    this.snapshots = snapshots;
  }

  @GetMapping
  public ResponseEntity<?> getHistory(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "90") int days,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null) {
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    }
    HistoryReport report = snapshots.getHistory(seasonId, provider, days);
    return ResponseEntity.ok(report);
  }

  private ResponseEntity<Map<String, String>> authorize(String suppliedApiKey) {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(
              Map.of(
                  "message",
                  "Data quality snapshot operations are disabled: API key is not configured"));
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
