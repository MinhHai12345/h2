package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationAuditEvent;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PublicationAuditEventRepository
    extends JpaRepository<PublicationAuditEvent, Long> {
  List<PublicationAuditEvent> findAllByPublicationIdOrderByOccurredAtAsc(Long publicationId);
}
