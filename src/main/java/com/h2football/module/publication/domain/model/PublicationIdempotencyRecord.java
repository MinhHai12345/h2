package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "publication_idempotency", uniqueConstraints =
    @UniqueConstraint(name = "uk_publication_idempotency_key", columnNames = "idempotency_key"))
public class PublicationIdempotencyRecord extends AuditableEntity {
  @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "idempotency_key", nullable = false, length = 128)
  private String idempotencyKey;

  @Column(name = "request_fingerprint", nullable = false, length = 64)
  private String requestFingerprint;

  @Column(name = "publication_id")
  private Long publicationId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  protected PublicationIdempotencyRecord() {}

  public PublicationIdempotencyRecord(String key, String fingerprint, Instant createdAt) {
    if (key == null || key.isBlank() || key.length() > 128
        || fingerprint == null || !fingerprint.matches("[a-f0-9]{64}") || createdAt == null) {
      throw new IllegalArgumentException("Invalid idempotency record");
    }
    this.idempotencyKey = key;
    this.requestFingerprint = fingerprint;
    this.createdAt = createdAt;
  }

  public void complete(Long id) {
    if (id == null || id <= 0) throw new IllegalArgumentException("Publication id is required");
    if (publicationId != null && !publicationId.equals(id)) {
      throw new IllegalStateException("Idempotency record is already bound");
    }
    publicationId = id;
  }

  public Long getPublicationId() { return publicationId; }
  public Instant getCreatedAt() { return createdAt; }
  public String getRequestFingerprint() { return requestFingerprint; }
}
