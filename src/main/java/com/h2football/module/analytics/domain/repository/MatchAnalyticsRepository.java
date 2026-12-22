package com.h2football.module.analytics.domain.repository;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MatchAnalyticsRepository extends JpaRepository<MatchAnalytics, Long> {
  @EntityGraph(attributePaths = {"match", "match.season", "match.homeTeam", "match.awayTeam"})
  Optional<MatchAnalytics> findByMatchIdAndProvider(Long matchId, Provider provider);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select a from MatchAnalytics a where a.match.id = :matchId and a.provider = :provider")
  Optional<MatchAnalytics> findByMatchIdAndProviderForUpdate(
      @Param("matchId") Long matchId, @Param("provider") Provider provider);

  @EntityGraph(attributePaths = {"match", "match.homeTeam", "match.awayTeam"})
  List<MatchAnalytics> findAllByMatchSeasonIdAndProviderOrderByMatchKickoffAtAsc(
      Long seasonId, Provider provider);

  @EntityGraph(
      attributePaths = {
        "match",
        "match.season",
        "match.season.league",
        "match.homeTeam",
        "match.awayTeam"
      })
  List<MatchAnalytics>
      findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
          Provider provider,
          MatchAnalyticsStatus status,
          Instant from,
          Instant to,
          Pageable pageable);
}
