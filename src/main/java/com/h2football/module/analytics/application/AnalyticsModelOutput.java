package com.h2football.module.analytics.application;

import com.h2football.module.analytics.application.MatchAnalyticsCalculator.MatchProbabilities;
import java.math.BigDecimal;

public record AnalyticsModelOutput(
    BigDecimal homeExpectedGoals,
    BigDecimal awayExpectedGoals,
    MatchProbabilities probabilities,
    BigDecimal matchAttractivenessIndex) {}
