package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationAttempt;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicationAttemptRepository extends JpaRepository<PublicationAttempt, Long> {
  List<PublicationAttempt> findAllByPublicationIdOrderByAttemptNumberAsc(Long publicationId);

  Optional<PublicationAttempt> findByPublicationIdAndAttemptNumber(
      Long publicationId, int attemptNumber);
}
