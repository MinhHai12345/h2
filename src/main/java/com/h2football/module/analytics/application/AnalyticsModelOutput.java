package com.h2football.module.analytics.application;

import java.math.BigDecimal;
import com.h2football.module.analytics.application.MatchAnalyticsCalculator.MatchProbabilities;

public record AnalyticsModelOutput(
    BigDecimal homeExpectedGoals,
    BigDecimal awayExpectedGoals,
    MatchProbabilities probabilities,
    BigDecimal matchAttractivenessIndex) {}
