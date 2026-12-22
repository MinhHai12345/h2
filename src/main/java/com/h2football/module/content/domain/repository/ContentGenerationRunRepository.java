package com.h2football.module.content.domain.repository;

import com.h2football.module.content.domain.model.ContentGenerationRun;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContentGenerationRunRepository extends JpaRepository<ContentGenerationRun, Long> {
  @Query(
      """
      select coalesce(sum(coalesce(r.promptTokens, 0) + coalesce(r.completionTokens, 0)), 0)
      from ContentGenerationRun r
      where r.createdAt >= :since and r.status <> 'SKIPPED'
      """)
  Long sumSuccessfulTokensSince(@Param("since") Instant since);

  @Query(
      """
      select r.status as status,
             coalesce(r.provider, 'unknown') as provider,
             coalesce(r.model, 'unknown') as model,
             count(r) as runCount,
             sum(coalesce(r.promptTokens, 0)) as promptTokens,
             sum(coalesce(r.completionTokens, 0)) as completionTokens,
             count(r.promptTokens) as promptTokenSampleCount,
             count(r.completionTokens) as completionTokenSampleCount,
             avg(r.latencyMillis) as averageLatencyMillis,
             avg(r.qualityScore) as averageQualityScore,
             count(r.qualityScore) as qualitySampleCount,
             sum(r.estimatedCostUsd) as estimatedCostUsd,
             count(r.estimatedCostUsd) as costSampleCount
      from ContentGenerationRun r
      where r.createdAt >= :from and r.createdAt < :to
      group by r.status, r.provider, r.model
      order by r.provider, r.model, r.status
      """)
  List<GenerationBreakdown> aggregateGenerationBreakdown(
      @Param("from") Instant from, @Param("to") Instant to);

  @Query(
      value =
          """
      select date(r.created_at) as activityDate,
             r.status as status,
             count(*) as runCount
      from content_generation_runs r
      where r.created_at >= :from and r.created_at < :to
      group by date(r.created_at), r.status
      order by date(r.created_at) asc, r.status asc
      """,
      nativeQuery = true)
  List<GenerationDailyAggregate> aggregateDailyGeneration(
      @Param("from") Instant from, @Param("to") Instant to);

  interface GenerationBreakdown {
    String getStatus();

    String getProvider();

    String getModel();

    long getRunCount();

    Long getPromptTokens();

    Long getCompletionTokens();

    long getPromptTokenSampleCount();

    long getCompletionTokenSampleCount();

    Double getAverageLatencyMillis();

    Double getAverageQualityScore();

    long getQualitySampleCount();

    java.math.BigDecimal getEstimatedCostUsd();

    long getCostSampleCount();
  }

  interface GenerationDailyAggregate {
    LocalDate getActivityDate();

    String getStatus();

    long getRunCount();
  }
}
