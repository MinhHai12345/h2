package com.h2football.module.analytics.scheduling;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.analytics.model-monitoring.automation")
public class ModelMonitoringAutomationProperties {
  private boolean automaticRollbackEnabled;
  private int consecutiveDegradationRuns = 3;
  private int driftWindowSize = 20;
  private java.math.BigDecimal driftThreshold = new java.math.BigDecimal("0.15");

  public boolean isAutomaticRollbackEnabled() { return automaticRollbackEnabled; }
  public void setAutomaticRollbackEnabled(boolean value) { automaticRollbackEnabled = value; }
  public int getConsecutiveDegradationRuns() { return consecutiveDegradationRuns; }
  public void setConsecutiveDegradationRuns(int value) { consecutiveDegradationRuns = value; }
  public int getDriftWindowSize() { return driftWindowSize; }
  public void setDriftWindowSize(int value) { driftWindowSize = value; }
  public java.math.BigDecimal getDriftThreshold() { return driftThreshold; }
  public void setDriftThreshold(java.math.BigDecimal value) { driftThreshold = value; }
}
