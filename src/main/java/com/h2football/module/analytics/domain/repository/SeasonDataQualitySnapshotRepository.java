package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.SeasonDataQualitySnapshot;
import com.h2football.module.identity.domain.model.Provider;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SeasonDataQualitySnapshotRepository
    extends JpaRepository<SeasonDataQualitySnapshot, Long> {
  Optional<SeasonDataQualitySnapshot> findByExecutionId(Long executionId);

  List<SeasonDataQualitySnapshot>
      findTop366BySeasonIdAndProviderAndCapturedAtGreaterThanEqualAndCapturedAtLessThanEqualOrderByCapturedAtDesc(
          Long seasonId, Provider provider, Instant from, Instant to);
}
