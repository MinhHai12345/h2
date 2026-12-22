package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationPerformanceSource;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublicationPerformanceSnapshotRepository
    extends JpaRepository<PublicationPerformanceSnapshot, Long> {
  List<PublicationPerformanceSnapshot>
      findAllByPublicationIdInAndObservedAtBetweenOrderByObservedAtAsc(
          List<Long> publicationIds, Instant from, Instant to);

  Optional<PublicationPerformanceSnapshot> findByPublicationIdAndObservedAtAndSource(
      Long publicationId, Instant observedAt, PublicationPerformanceSource source);

  @Query(
      value =
          """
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
            and s.observed_at < :to
            and s.observed_at = (
              select max(s2.observed_at)
              from publication_performance_snapshots s2
              where s2.publication_id = p.id and s2.observed_at < :to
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
          """,
      nativeQuery = true)
  List<GeneratedContentPerformanceAggregate> aggregateGeneratedContentPerformance(
      @Param("from") Instant from, @Param("to") Instant to);

  interface GeneratedContentPerformanceAggregate {
    String getChannelId();

    long getPublicationCount();

    long getViews();

    long getReactions();

    long getForwards();

    long getComments();
  }

  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot> findAllByObservedAtLessThanOrderByObservedAtDesc(
      Instant observedAt);

  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot>
      findAllByObservedAtLessThanAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanOrderByObservedAtDesc(
          Instant observedAt, Instant publishedFrom, Instant publishedTo);

  // Inclusive-bound variants used by publication reporting services.
  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot> findAllByObservedAtLessThanEqualOrderByObservedAtDesc(
      Instant observedAt);

  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot>
      findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
          Instant observedAt, Instant publishedFrom, Instant publishedTo);
}
