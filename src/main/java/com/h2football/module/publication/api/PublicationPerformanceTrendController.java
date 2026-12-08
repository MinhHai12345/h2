package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationPerformanceTrendService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/operations/trends")
public class PublicationPerformanceTrendController {
  private final PublicationPerformanceTrendService trends;

  public PublicationPerformanceTrendController(PublicationPerformanceTrendService trends) {
    this.trends = trends;
  }

  @GetMapping
  public PublicationPerformanceTrendService.PerformanceTrendReport report(
      @RequestParam Instant from, @RequestParam Instant to) {
    return trends.report(from, to);
  }
}
