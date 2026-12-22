package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.SeasonDataQualityTrendApplicationService;
import com.h2football.module.analytics.application.SeasonDataQualityTrendApplicationService.TrendReport;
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
@RequestMapping("/api/v1/seasons/{seasonId}/analytics-data-quality/trends")
public class SeasonDataQualityTrendController {
  private final SeasonDataQualityTrendApplicationService trends;

  @Value("${app.ingestion.operations.api-key:}")
  private String configuredApiKey;

  public SeasonDataQualityTrendController(SeasonDataQualityTrendApplicationService trends) {
    this.trends = trends;
  }

  @GetMapping
  public ResponseEntity<?> getTrend(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "30") int days,
      @RequestHeader(name = "X-Ingestion-Admin-Key", required = false) String suppliedApiKey) {
    ResponseEntity<Map<String, String>> authorization = authorize(suppliedApiKey);
    if (authorization != null) {
      return ResponseEntity.status(authorization.getStatusCode()).body(authorization.getBody());
    }
    TrendReport report = trends.getTrend(seasonId, days);
    return ResponseEntity.ok(report);
  }

  private ResponseEntity<Map<String, String>> authorize(String suppliedApiKey) {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
          .body(
              Map.of(
                  "message",
                  "Data quality trend operations are disabled: API key is not configured"));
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
