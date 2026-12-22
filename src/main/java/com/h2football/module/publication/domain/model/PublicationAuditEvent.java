package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(
    name = "publication_audit_events",
    indexes = {
      @Index(
          name = "idx_publication_audit_publication_time",
          columnList = "publication_id, occurred_at")
    })
public class PublicationAuditEvent extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "publication_id", nullable = false)
  private Publication publication;

  @Column(name = "event_type", nullable = false, length = 64)
  private String eventType;

  @Column(name = "previous_status", length = 32)
  private String previousStatus;

  @Column(name = "new_status", length = 32)
  private String newStatus;

  @Column(name = "provider_platform", length = 32)
  private String providerPlatform;

  @Column(name = "attempt_number")
  private Integer attemptNumber;

  @Column(name = "actor", length = 120)
  private String actor;

  @Column(name = "reason", length = 500)
  private String reason;

  @Column(name = "occurred_at", nullable = false)
  private Instant occurredAt;

  protected PublicationAuditEvent() {}

  public PublicationAuditEvent(
      Publication publication,
      String eventType,
      String previousStatus,
      String newStatus,
      String providerPlatform,
      Integer attemptNumber,
      String actor,
      String reason,
      Instant occurredAt) {
    if (publication == null || eventType == null || eventType.isBlank() || occurredAt == null) {
      throw new IllegalArgumentException("Audit event metadata is incomplete");
    }
    this.publication = publication;
    this.eventType = eventType;
    this.previousStatus = previousStatus;
    this.newStatus = newStatus;
    this.providerPlatform = providerPlatform;
    this.attemptNumber = attemptNumber;
    this.actor = actor;
    this.reason = reason;
    this.occurredAt = occurredAt;
  }

  public Long getId() {
    return id;
  }

  public Publication getPublication() {
    return publication;
  }

  public String getEventType() {
    return eventType;
  }

  public String getPreviousStatus() {
    return previousStatus;
  }

  public String getNewStatus() {
    return newStatus;
  }

  public String getProviderPlatform() {
    return providerPlatform;
  }

  public Integer getAttemptNumber() {
    return attemptNumber;
  }

  public String getActor() {
    return actor;
  }

  public String getReason() {
    return reason;
  }

  public Instant getOccurredAt() {
    return occurredAt;
  }
}
