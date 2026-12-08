package com.h2football.module.publication.api;

import com.h2football.module.publication.application.ContentPerformanceIntelligenceService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/performance")
public class ContentPerformanceIntelligenceController {
  private final ContentPerformanceIntelligenceService intelligence;

  public ContentPerformanceIntelligenceController(
      ContentPerformanceIntelligenceService intelligence) {
    this.intelligence = intelligence;
  }

  @GetMapping("/intelligence")
  public ContentPerformanceIntelligenceService.IntelligenceReport report(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return intelligence.report(from, to);
  }
}
