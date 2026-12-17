package com.h2football.module.analytics.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.identity.domain.model.Provider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ScorelineDistributionApplicationService {
  private final MatchAnalyticsApplicationService matchAnalytics;
  private final ScorelineDistributionCalculator calculator;

  public ScorelineDistributionApplicationService(
      MatchAnalyticsApplicationService matchAnalytics,
      ScorelineDistributionCalculator calculator) {
    this.matchAnalytics = matchAnalytics;
    this.calculator = calculator;
  }

  @Transactional(readOnly = true)
  public ScorelineDistributionCalculator.ScorelineDistribution calculate(
      Long matchId, Provider provider) {
    MatchAnalytics snapshot = matchAnalytics.findByMatch(matchId, provider);
    if (snapshot.getStatus() != MatchAnalyticsStatus.READY
        || snapshot.getHomeExpectedGoals() == null
        || snapshot.getAwayExpectedGoals() == null) {
      throw new IllegalStateException(
          "Scoreline distribution requires a ready match analytics snapshot");
    }
    return calculator.calculate(
        snapshot.getHomeExpectedGoals(), snapshot.getAwayExpectedGoals());
  }
}
