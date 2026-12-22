package com.h2football.module.publication.api;

import com.h2football.module.publication.application.LlmCostIntelligenceService;
import com.h2football.module.publication.application.LlmCostIntelligenceService.CostReport;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/generation/cost-intelligence")
public class LlmCostIntelligenceController {
  private final LlmCostIntelligenceService intelligence;

  public LlmCostIntelligenceController(LlmCostIntelligenceService intelligence) {
    this.intelligence = intelligence;
  }

  @GetMapping
  public CostReport report(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to) {
    return intelligence.report(from, to);
  }
}
