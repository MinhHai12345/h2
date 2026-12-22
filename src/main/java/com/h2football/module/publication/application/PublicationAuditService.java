package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAuditEvent;
import com.h2football.module.publication.domain.repository.PublicationAuditEventRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationAuditService {
  private final PublicationAuditEventRepository events;
  private final Clock clock;

  public PublicationAuditService(PublicationAuditEventRepository events, Clock clock) {
    this.events = events;
    this.clock = clock;
  }

  @Transactional
  public void record(
      Publication publication,
      String eventType,
      String previousStatus,
      String newStatus,
      String actor,
      String reason) {
    events.save(
        new PublicationAuditEvent(
            publication,
            eventType,
            previousStatus,
            newStatus,
            publication.getProviderPlatform(),
            publication.getAttemptCount(),
            actor,
            sanitize(reason),
            Instant.now(clock)));
  }

  @Transactional(readOnly = true)
  public List<PublicationAuditEvent> history(Long publicationId) {
    return events.findAllByPublicationIdOrderByOccurredAtAsc(publicationId);
  }

  private String sanitize(String value) {
    if (value == null || value.isBlank()) return null;
    String safe =
        value.replaceAll(
            "(?i)(access_token|bot-token|authorization|page-access-token|client_secret)"
                + "\\s*[:=]\\s*(?:Bearer\\s+)?[^\\s,;&]+",
            "$1=[redacted]");
    return safe.length() <= 500 ? safe : safe.substring(0, 500);
  }
}
