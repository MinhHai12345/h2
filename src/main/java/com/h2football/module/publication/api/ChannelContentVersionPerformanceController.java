package com.h2football.module.publication.api;

import com.h2football.module.publication.application.ChannelContentVersionPerformanceService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/performance")
public class ChannelContentVersionPerformanceController {
  private final ChannelContentVersionPerformanceService performance;

  public ChannelContentVersionPerformanceController(
      ChannelContentVersionPerformanceService performance) {
    this.performance = performance;
  }

  @GetMapping("/content-versions")
  public ChannelContentVersionPerformanceService.VersionComparisonReport report(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return performance.report(from, to);
  }
}
