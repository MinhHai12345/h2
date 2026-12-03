package com.h2football.module.workflow.api;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.workflow.application.DataReadinessService;
import com.h2football.module.workflow.application.DataReadinessService.DataReadinessReport;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/data-readiness")
public class DataReadinessController {
  private final DataReadinessService readinessService;

  public DataReadinessController(DataReadinessService readinessService) {
    this.readinessService = readinessService;
  }

  @GetMapping("/seasons/{seasonId}")
  public DataReadinessReport inspectSeason(
      @PathVariable @Positive Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return readinessService.inspect(seasonId, provider);
  }
}
