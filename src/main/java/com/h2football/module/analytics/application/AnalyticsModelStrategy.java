package com.h2football.module.analytics.application;

public interface AnalyticsModelStrategy {
  String modelVersion();

  AnalyticsModelOutput calculate(AnalyticsModelInput input);
}
