package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationDeadLetterService {
  private final PublicationRepository publications;
  private final PublicationAuditService audit;
  private final Clock clock;

  public PublicationDeadLetterService(
      PublicationRepository publications, PublicationAuditService audit, Clock clock) {
    this.publications = publications;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional
  public Publication moveToDeadLetter(Long id, String reason) {
    Publication publication = lock(id);
    String before = publication.getStatus().name();
    publication.moveToDeadLetter(reason, Instant.now(clock));
    audit.record(
        publication, "DEAD_LETTERED", before, publication.getStatus().name(), "SYSTEM", reason);
    return publications.save(publication);
  }

  @Transactional
  public Publication requeue(Long id, String operator, String reason) {
    Publication publication = lock(id);
    String before = publication.getStatus().name();
    publication.requeueFromDeadLetter(Instant.now(clock));
    audit.record(
        publication,
        "DEAD_LETTER_REQUEUED",
        before,
        publication.getStatus().name(),
        operator,
        reason);
    return publications.save(publication);
  }

  @Transactional(readOnly = true)
  public List<Publication> list() {
    return publications.findAllByStatusOrderByUpdatedAtAsc(PublicationStatus.DEAD_LETTER);
  }

  private Publication lock(Long id) {
    return publications
        .findByIdForUpdate(id)
        .orElseThrow(() -> new PublicationNotFoundException(id));
  }
}
