package com.h2football.module.match.domain.repository;

import java.math.BigDecimal;

public interface MatchExpectedGoalsCoverageProjection {
  Long getMatchId();

  BigDecimal getHomeExpectedGoals();

  BigDecimal getAwayExpectedGoals();
}
