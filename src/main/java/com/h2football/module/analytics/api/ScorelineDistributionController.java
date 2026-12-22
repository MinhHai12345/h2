package com.h2football.module.analytics.api;

import com.h2football.module.analytics.application.ScorelineDistributionApplicationService;
import com.h2football.module.analytics.application.ScorelineDistributionCalculator.ScorelineDistribution;
import com.h2football.module.identity.domain.model.Provider;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/matches")
public class ScorelineDistributionController {
  private final ScorelineDistributionApplicationService scorelines;

  public ScorelineDistributionController(ScorelineDistributionApplicationService scorelines) {
    this.scorelines = scorelines;
  }

  @GetMapping("/{matchId}/scoreline-distribution")
  public ScorelineDistribution getScorelineDistribution(
      @PathVariable Long matchId,
      @RequestParam(defaultValue = "SOFASCORE") Provider provider) {
    return scorelines.calculate(matchId, provider);
  }
}
