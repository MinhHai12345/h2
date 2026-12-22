package com.h2football.module.content.domain.repository;

import com.h2football.module.content.domain.model.ContentGenerationRun;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ContentGenerationRunRepository extends JpaRepository<ContentGenerationRun, Long> {
  @Query("""
      select coalesce(sum(coalesce(r.promptTokens, 0) + coalesce(r.completionTokens, 0)), 0)
      from ContentGenerationRun r
      where r.createdAt >= :since and r.status <> 'SKIPPED'
      """)
  Long sumSuccessfulTokensSince(@Param("since") Instant since);

  @Query("""
      select r.status as status,
             coalesce(r.provider, 'unknown') as provider,
             coalesce(r.model, 'unknown') as model,
             count(r) as runCount,
             sum(coalesce(r.promptTokens, 0)) as promptTokens,
             sum(coalesce(r.completionTokens, 0)) as completionTokens,
             avg(r.latencyMillis) as averageLatencyMillis,
             avg(r.qualityScore) as averageQualityScore,
             sum(r.estimatedCostUsd) as estimatedCostUsd
      from ContentGenerationRun r
      where r.createdAt >= :from and r.createdAt < :to
      group by r.status, r.provider, r.model
      order by r.provider, r.model, r.status
      """)
  List<GenerationBreakdown> aggregateGenerationBreakdown(
      @Param("from") Instant from, @Param("to") Instant to);

  @Query(value = """
      select date(r.created_at) as activityDate,
             r.status as status,
             count(*) as runCount
      from content_generation_runs r
      where r.created_at >= :from and r.created_at < :to
      group by date(r.created_at), r.status
      order by date(r.created_at) asc, r.status asc
      """, nativeQuery = true)
  List<GenerationDailyAggregate> aggregateDailyGeneration(
      @Param("from") Instant from, @Param("to") Instant to);

  @Query(value = """
      select p.channel_id as channelId,
             count(distinct p.id) as publicationCount,
             coalesce(sum(s.views), 0) as views,
             coalesce(sum(s.reactions), 0) as reactions,
             coalesce(sum(s.forwards), 0) as forwards,
             coalesce(sum(s.comments), 0) as comments
      from publication_performance_snapshots s
      join publications p on p.id = s.publication_id
      where p.status = 'PUBLISHED'
        and p.published_at >= :from and p.published_at < :to
        and s.observed_at <= :to
        and s.observed_at = (
          select max(s2.observed_at)
          from publication_performance_snapshots s2
          where s2.publication_id = p.id and s2.observed_at <= :to
        )
        and s.id = (
          select max(s3.id)
          from publication_performance_snapshots s3
          where s3.publication_id = p.id and s3.observed_at = s.observed_at
        )
        and exists (
          select 1
          from content_generation_runs gr
          where gr.draft_id = p.draft_id
            and gr.status = 'SUCCEEDED'
            and gr.created_at >= :from and gr.created_at < :to
        )
      group by p.channel_id
      order by p.channel_id asc
      """, nativeQuery = true)
  List<PublishedPerformanceAggregate> aggregatePublishedPerformanceForGeneratedDrafts(
      @Param("from") Instant from, @Param("to") Instant to);

  interface GenerationBreakdown {
    String getStatus();
    String getProvider();
    String getModel();
    long getRunCount();
    Long getPromptTokens();
    Long getCompletionTokens();
    Double getAverageLatencyMillis();
    Double getAverageQualityScore();
    java.math.BigDecimal getEstimatedCostUsd();
  }

  interface GenerationDailyAggregate {
    LocalDate getActivityDate();
    String getStatus();
    long getRunCount();
  }

  interface PublishedPerformanceAggregate {
    String getChannelId();
    long getPublicationCount();
    long getViews();
    long getReactions();
    long getForwards();
    long getComments();
  }
}
