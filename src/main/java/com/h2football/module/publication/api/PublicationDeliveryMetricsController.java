package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationDeliveryMetricsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/operations")
public class PublicationDeliveryMetricsController {
  private final PublicationDeliveryMetricsService metrics;

  public PublicationDeliveryMetricsController(PublicationDeliveryMetricsService metrics) {
    this.metrics = metrics;
  }

  @GetMapping("/metrics")
  public PublicationDeliveryMetricsService.Snapshot metrics() {
    return metrics.snapshot();
  }
}
