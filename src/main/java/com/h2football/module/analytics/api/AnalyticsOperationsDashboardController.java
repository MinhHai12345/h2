package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.AnalyticsOperationsDashboardApplicationService;
import com.h2football.module.analytics.application.AnalyticsOperationsDashboardApplicationService.AnalyticsOperationsDashboard;
import com.h2football.module.identity.domain.model.Provider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seasons/{seasonId}/analytics-operations")
public class AnalyticsOperationsDashboardController {
  private final AnalyticsOperationsDashboardApplicationService dashboard;

  public AnalyticsOperationsDashboardController(
      AnalyticsOperationsDashboardApplicationService dashboard) {
    this.dashboard = dashboard;
  }

  @GetMapping
  public AnalyticsOperationsDashboard getDashboard(
      @PathVariable Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return dashboard.getDashboard(seasonId, provider);
  }
}
