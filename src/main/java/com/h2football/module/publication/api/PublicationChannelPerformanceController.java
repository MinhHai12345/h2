package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationChannelPerformanceService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/operations/channel-performance")
public class PublicationChannelPerformanceController {
  private final PublicationChannelPerformanceService performance;

  public PublicationChannelPerformanceController(
      PublicationChannelPerformanceService performance) {
    this.performance = performance;
  }

  @GetMapping
  public PublicationChannelPerformanceService.ChannelPerformanceReport report(
      @RequestParam Instant from, @RequestParam Instant to) {
    return performance.report(from, to);
  }
}
