package com.h2football.module.analytics.scheduling;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Enables the opt-in Quartz data-quality schedule. */
@Configuration
@EnableConfigurationProperties(SeasonAnalyticsDataQualityJobProperties.class)
public class SeasonAnalyticsDataQualitySchedulingConfiguration {
  @Bean
  ApplicationRunner registerSeasonAnalyticsDataQualityJob(
      SeasonAnalyticsDataQualityQuartzScheduler scheduler) {
    return arguments -> scheduler.register();
  }
}
