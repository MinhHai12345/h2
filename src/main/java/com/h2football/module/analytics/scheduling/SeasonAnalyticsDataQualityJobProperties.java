package com.h2football.module.analytics.scheduling;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Runtime settings for the recurring season data-quality workflow. */
@ConfigurationProperties(prefix = "app.analytics.data-quality.job")
public class SeasonAnalyticsDataQualityJobProperties {
  private boolean enabled;
  private String cron = "0 30 3 * * ?";
  private boolean runOnStartup;
  private List<Long> seasonIds = new ArrayList<>();
  private int limit = 200;
  private boolean dryRun = true;

  public boolean isEnabled() {
    return enabled;
  }

  public void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  public String getCron() {
    return cron;
  }

  public void setCron(String cron) {
    this.cron = cron;
  }

  public boolean isRunOnStartup() {
    return runOnStartup;
  }

  public void setRunOnStartup(boolean runOnStartup) {
    this.runOnStartup = runOnStartup;
  }

  public List<Long> getSeasonIds() {
    return new ArrayList<>(seasonIds);
  }

  public void setSeasonIds(List<Long> seasonIds) {
    this.seasonIds = seasonIds == null ? new ArrayList<>() : new ArrayList<>(seasonIds);
  }

  public int getLimit() {
    return limit;
  }

  public void setLimit(int limit) {
    this.limit = limit;
  }

  public boolean isDryRun() {
    return dryRun;
  }

  public void setDryRun(boolean dryRun) {
    this.dryRun = dryRun;
  }
}
