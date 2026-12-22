package com.h2football.module.publication.api;

import com.h2football.module.publication.application.ContentGenerationMonitoringService;
import com.h2football.module.publication.application.ContentGenerationMonitoringService.MonitoringReport;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/generation")
public class ContentGenerationMonitoringController {
  private final ContentGenerationMonitoringService monitoring;

  public ContentGenerationMonitoringController(ContentGenerationMonitoringService monitoring) {
    this.monitoring = monitoring;
  }

  @GetMapping("/monitoring")
  public MonitoringReport report(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to) {
    return monitoring.report(from, to);
  }
}
