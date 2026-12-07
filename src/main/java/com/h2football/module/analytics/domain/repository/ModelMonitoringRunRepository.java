package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.ModelMonitoringRun;
import com.h2football.module.identity.domain.model.Provider;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelMonitoringRunRepository extends JpaRepository<ModelMonitoringRun, Long> {
  List<ModelMonitoringRun> findTop100BySeasonIdAndProviderOrderByCheckedAtDescIdDesc(
      Long seasonId, Provider provider);
}
