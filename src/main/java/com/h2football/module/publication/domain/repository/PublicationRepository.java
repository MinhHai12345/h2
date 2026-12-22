package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationStatus;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublicationRepository extends JpaRepository<Publication, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Publication p where p.draft.id = :draftId and p.channelId = :channelId")
  @EntityGraph(attributePaths = {"draft", "draft.analytics", "draft.evidence"})
  Optional<Publication> findForUpdate(
      @Param("draftId") Long draftId, @Param("channelId") String channelId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select p from Publication p where p.id = :publicationId")
  @EntityGraph(attributePaths = {"draft", "draft.analytics", "draft.evidence"})
  Optional<Publication> findByIdForUpdate(@Param("publicationId") Long publicationId);

  @Override
  @EntityGraph(attributePaths = {"draft", "draft.analytics", "draft.evidence"})
  Optional<Publication> findById(Long id);

  @EntityGraph(attributePaths = {"draft"})
  List<Publication> findAllByDraftIdInAndChannelIdAndStatus(
      List<Long> draftIds, String channelId, PublicationStatus status);

  long countByStatus(PublicationStatus status);

  long countByStatusAndPublishedAtAfter(PublicationStatus status, Instant publishedAfter);

  long countByStatusAndUpdatedAtAfter(PublicationStatus status, Instant updatedAfter);

  @EntityGraph(attributePaths = {"draft"})
  Page<Publication> findAllByOrderByUpdatedAtDesc(Pageable pageable);

  @EntityGraph(attributePaths = {"draft"})
  Page<Publication> findAllByStatusOrderByUpdatedAtDesc(
      PublicationStatus status, Pageable pageable);

  @EntityGraph(attributePaths = {"draft"})
  List<Publication> findAllByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
      PublicationStatus status, Instant updatedBefore);

  @EntityGraph(attributePaths = {"draft"})
  List<Publication> findAllByStatusOrderByUpdatedAtAsc(PublicationStatus status);

  @EntityGraph(attributePaths = {"draft"})
  List<Publication> findAllByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc(
      PublicationStatus status, Instant scheduledAt, Pageable pageable);

  @EntityGraph(attributePaths = {"draft"})
  List<Publication> findAllByStatusAndNextRetryAtLessThanEqualOrderByNextRetryAtAsc(
      PublicationStatus status, Instant nextRetryAt, Pageable pageable);

  @Query(
      value =
          """
          select date(created_at) as activityDate,
                 channel_id as channelId,
                 status as status,
                 count(*) as publicationCount,
                 sum(attempt_count) as totalAttempts
          from publications
          where created_at >= :from and created_at < :to
          group by date(created_at), channel_id, status
          order by date(created_at) asc, channel_id asc
          """,
      nativeQuery = true)
  List<PublicationDailyAggregate> aggregatePublicationTrends(
      @Param("from") Instant from, @Param("to") Instant to);

  interface PublicationDailyAggregate {
    java.time.LocalDate getActivityDate();

    String getChannelId();

    String getStatus();

    long getPublicationCount();

    Long getTotalAttempts();
  }

  @Query(
      """
      select p.channelId as channelId,
             p.status as status,
             count(p) as publicationCount,
             sum(p.attemptCount) as totalAttempts
      from Publication p
      where p.createdAt >= :from and p.createdAt < :to
      group by p.channelId, p.status
      order by p.channelId asc
      """)
  List<ChannelStatusAggregate> aggregateChannelPerformance(
      @Param("from") Instant from, @Param("to") Instant to);

  interface ChannelStatusAggregate {
    String getChannelId();

    PublicationStatus getStatus();

    long getPublicationCount();

    Long getTotalAttempts();
  }

  @EntityGraph(attributePaths = {"draft"})
  @Query(
      """
      select p from Publication p
      where (
        (p.status in :scheduledStatuses and p.scheduledAt >= :from and p.scheduledAt < :to)
        or (p.status = :publishedStatus and p.publishedAt >= :from and p.publishedAt < :to)
      )
      order by coalesce(p.scheduledAt, p.publishedAt) asc
      """)
  List<Publication> findCalendarEvents(
      @Param("scheduledStatuses") List<PublicationStatus> scheduledStatuses,
      @Param("publishedStatus") PublicationStatus publishedStatus,
      @Param("from") Instant from,
      @Param("to") Instant to,
      Pageable pageable);
}
