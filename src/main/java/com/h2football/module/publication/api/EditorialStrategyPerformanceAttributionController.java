package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialStrategyPerformanceAttributionService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/performance")
public class EditorialStrategyPerformanceAttributionController {
  private final EditorialStrategyPerformanceAttributionService attribution;

  public EditorialStrategyPerformanceAttributionController(
      EditorialStrategyPerformanceAttributionService attribution) {
    this.attribution = attribution;
  }

  @GetMapping("/strategy-attribution")
  public EditorialStrategyPerformanceAttributionService.AttributionReport report(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return attribution.report(from, to);
  }
}
