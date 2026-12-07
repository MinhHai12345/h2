package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.Publication;
import jakarta.persistence.LockModeType;
import java.util.Optional;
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
}
