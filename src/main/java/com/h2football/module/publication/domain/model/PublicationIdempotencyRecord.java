package com.h2football.module.publication.domain.model;

import com.h2football.entity.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;

@Entity
@Table(
    name = "publication_idempotency",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_publication_idempotency_key", columnNames = "idempotency_key"))
public class PublicationIdempotencyRecord extends AuditableEntity {
  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  private Long id;

  @Column(name = "idempotency_key", nullable = false, length = 128)
  private String idempotencyKey;

  @Column(name = "request_fingerprint", nullable = false, length = 64)
  private String requestFingerprint;

  @Column(name = "publication_id")
  private Long publicationId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "lease_expires_at")
  private Instant leaseExpiresAt;

  protected PublicationIdempotencyRecord() {}

  public PublicationIdempotencyRecord(
      String key, String fingerprint, Instant createdAt, Instant leaseExpiresAt) {
    if (key == null
        || key.isBlank()
        || key.length() > 128
        || fingerprint == null
        || !fingerprint.matches("[a-f0-9]{64}")
        || createdAt == null
        || leaseExpiresAt == null
        || !leaseExpiresAt.isAfter(createdAt)) {
      throw new IllegalArgumentException("Invalid idempotency record");
    }
    this.idempotencyKey = key;
    this.requestFingerprint = fingerprint;
    this.createdAt = createdAt;
    this.leaseExpiresAt = leaseExpiresAt;
  }

  public void complete(Long id) {
    if (id == null || id <= 0) {
      throw new IllegalArgumentException("Publication id is required");
    }
    if (publicationId != null && !publicationId.equals(id)) {
      throw new IllegalStateException("Idempotency record is already bound");
    }
    publicationId = id;
    leaseExpiresAt = null;
  }

  public Long getPublicationId() {
    return publicationId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getLeaseExpiresAt() {
    return leaseExpiresAt;
  }

  public String getRequestFingerprint() {
    return requestFingerprint;
  }
}
