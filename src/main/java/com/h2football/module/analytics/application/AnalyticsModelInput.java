package com.h2football.module.analytics.application;

import java.math.BigDecimal;

public record AnalyticsModelInput(
    BigDecimal baseHomeExpectedGoals,
    BigDecimal baseAwayExpectedGoals,
    BigDecimal homeForm,
    BigDecimal awayForm,
    BigDecimal homeAttackingIndex,
    BigDecimal homeDefensiveIndex,
    BigDecimal awayAttackingIndex,
    BigDecimal awayDefensiveIndex,
    BigDecimal combinedLineupCoveragePercent) {}
