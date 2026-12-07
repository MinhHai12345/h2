package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.SeasonDataQualityExecution;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonDataQualityExecutionRepository
    extends JpaRepository<SeasonDataQualityExecution, Long> {
  List<SeasonDataQualityExecution> findTop100ByOrderByCreatedAtDesc();

  List<SeasonDataQualityExecution> findTop100BySeasonIdOrderByCreatedAtDesc(Long seasonId);

  List<SeasonDataQualityExecution>
      findTop501BySeasonIdAndStartedAtGreaterThanEqualAndStartedAtLessThanOrderByStartedAtDesc(
          Long seasonId, Instant from, Instant to);

  long countByRetryOfExecutionId(Long retryOfExecutionId);
}
