package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationPerformanceSource;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicationPerformanceSnapshotRepository
    extends JpaRepository<PublicationPerformanceSnapshot, Long> {
  List<PublicationPerformanceSnapshot>
      findAllByPublicationIdInAndObservedAtBetweenOrderByObservedAtAsc(
          List<Long> publicationIds, Instant from, Instant to);

  Optional<PublicationPerformanceSnapshot> findByPublicationIdAndObservedAtAndSource(
      Long publicationId, Instant observedAt, PublicationPerformanceSource source);

  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot> findAllByObservedAtLessThanEqualOrderByObservedAtDesc(
      Instant observedAt);

  @EntityGraph(attributePaths = {"publication", "publication.draft", "publication.draft.evidence"})
  List<PublicationPerformanceSnapshot>
      findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
          Instant observedAt, Instant publishedFrom, Instant publishedTo);
}
