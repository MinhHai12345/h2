package com.h2football.module.workflow.api;

import com.h2football.module.identity.domain.model.Provider;
import com.h2football.module.workflow.application.SeasonDataCoverageService;
import com.h2football.module.workflow.application.SeasonDataCoverageService.CoverageGapPage;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/data-readiness")
public class SeasonDataCoverageController {
  private final SeasonDataCoverageService coverageService;

  public SeasonDataCoverageController(SeasonDataCoverageService coverageService) {
    this.coverageService = coverageService;
  }

  @GetMapping("/seasons/{seasonId}/gaps")
  public CoverageGapPage inspectGaps(
      @PathVariable @Positive Long seasonId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider,
      @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit,
      @RequestParam(defaultValue = "0") @Min(0) int offset) {
    return coverageService.inspect(seasonId, provider, limit, offset);
  }
}
