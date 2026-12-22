package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationAuditService;
import com.h2football.module.publication.application.PublicationDeadLetterService;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAuditEvent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fb/publications/operations")
public class PublicationDeliveryOperationsController {
  private final PublicationDeadLetterService deadLetters;
  private final PublicationAuditService audit;

  public PublicationDeliveryOperationsController(
      PublicationDeadLetterService deadLetters, PublicationAuditService audit) {
    this.deadLetters = deadLetters;
    this.audit = audit;
  }

  @GetMapping("/dead-letter")
  public List<PublicationResponse> deadLetters() {
    return deadLetters.list().stream().map(PublicationResponse::from).toList();
  }

  @PostMapping("/{publicationId}/dead-letter/requeue")
  public PublicationResponse requeue(
      @PathVariable Long publicationId, @Valid @RequestBody RequeueRequest request) {
    return PublicationResponse.from(
        deadLetters.requeue(publicationId, request.operator(), request.reason()));
  }

  @GetMapping("/{publicationId}/audit")
  public List<AuditResponse> audit(@PathVariable Long publicationId) {
    return this.audit.history(publicationId).stream().map(AuditResponse::from).toList();
  }

  public record RequeueRequest(
      @NotBlank @Size(max = 120) String operator, @NotBlank @Size(max = 500) String reason) {}

  public record PublicationResponse(
      Long id,
      String status,
      int attempts,
      String provider,
      String providerPostId,
      String lastErrorCode,
      Instant nextRetryAt) {
    static PublicationResponse from(Publication p) {
      return new PublicationResponse(
          p.getId(),
          p.getStatus().name(),
          p.getAttemptCount(),
          p.getProviderPlatform(),
          p.getProviderPostId(),
          p.getLastErrorCode(),
          p.getNextRetryAt());
    }
  }

  public record AuditResponse(
      Long id,
      String eventType,
      String previousStatus,
      String newStatus,
      String provider,
      Integer attempt,
      String actor,
      String reason,
      Instant occurredAt) {
    static AuditResponse from(PublicationAuditEvent e) {
      return new AuditResponse(
          e.getId(),
          e.getEventType(),
          e.getPreviousStatus(),
          e.getNewStatus(),
          e.getProviderPlatform(),
          e.getAttemptNumber(),
          e.getActor(),
          e.getReason(),
          e.getOccurredAt());
    }
  }
}
