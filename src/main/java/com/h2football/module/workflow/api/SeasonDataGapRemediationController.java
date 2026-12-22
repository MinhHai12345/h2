package com.h2football.module.workflow.api;

import com.h2football.module.workflow.application.SeasonDataGapRemediationService;
import com.h2football.module.workflow.application.SeasonDataGapRemediationService.DataStream;
import com.h2football.module.workflow.application.SeasonDataGapRemediationService.RemediationBatchResult;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/data-readiness/seasons/{seasonId}/gaps")
public class SeasonDataGapRemediationController {
  private final SeasonDataGapRemediationService remediationService;

  public SeasonDataGapRemediationController(SeasonDataGapRemediationService remediationService) {
    this.remediationService = remediationService;
  }

  @PostMapping("/remediate")
  public RemediationBatchResult remediate(
      @PathVariable @Positive Long seasonId,
      @Valid @RequestBody RemediationRequest request) {
    return remediationService.remediate(seasonId, request.matchIds(), request.streams());
  }

  public record RemediationRequest(
      @NotEmpty @Size(max = 50) List<@Positive Long> matchIds,
      @NotEmpty List<DataStream> streams) {}
}
