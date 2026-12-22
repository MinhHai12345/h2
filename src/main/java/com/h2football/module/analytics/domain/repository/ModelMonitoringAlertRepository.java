package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelMonitoringAlert;
import com.h2football.module.analytics.domain.model.ModelMonitoringAlertStatus;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelMonitoringAlertRepository extends JpaRepository<ModelMonitoringAlert, Long> {
  Optional<ModelMonitoringAlert> findBySeasonIdAndProviderAndModelVersionAndMetricKey(
      Long seasonId, Provider provider, String modelVersion, String metricKey);

  List<ModelMonitoringAlert> findAllBySeasonIdAndProviderOrderByLastDetectedAtDesc(
      Long seasonId, Provider provider);

  List<ModelMonitoringAlert> findAllByStatusOrderByLastDetectedAtDesc(
      ModelMonitoringAlertStatus status);
}
