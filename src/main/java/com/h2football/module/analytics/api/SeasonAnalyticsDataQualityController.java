package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService;
import com.h2football.module.analytics.application.SeasonAnalyticsDataQualityApplicationService.SeasonAnalyticsDataQualityReport;
import com.h2football.module.identity.domain.model.Provider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/analytics-data-quality")
public class SeasonAnalyticsDataQualityController {
  private final SeasonAnalyticsDataQualityApplicationService dataQuality;

  public SeasonAnalyticsDataQualityController(
      SeasonAnalyticsDataQualityApplicationService dataQuality) {
    this.dataQuality = dataQuality;
  }

  @GetMapping
  public SeasonAnalyticsDataQualityReport getReport(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return dataQuality.assess(seasonId, provider);
  }
}
