package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationIdempotencyRecord;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PublicationIdempotencyRepository
    extends JpaRepository<PublicationIdempotencyRecord, Long> {
  Optional<PublicationIdempotencyRecord> findByIdempotencyKey(String idempotencyKey);

  void deleteByIdempotencyKey(String idempotencyKey);

  @Modifying
  @Query(
      value =
          """
          INSERT IGNORE INTO publication_idempotency
            (idempotency_key, request_fingerprint, created_at, updated_at, lease_expires_at)
          VALUES (:key, :fingerprint, :now, :now, :leaseExpiresAt)
          """,
      nativeQuery = true)
  int insertIfAbsent(
      @Param("key") String key,
      @Param("fingerprint") String fingerprint,
      @Param("now") Instant now,
      @Param("leaseExpiresAt") Instant leaseExpiresAt);

  @Modifying
  @Query(
      value =
          """
          UPDATE publication_idempotency
          SET lease_expires_at = :leaseExpiresAt, updated_at = :now
          WHERE idempotency_key = :key
            AND request_fingerprint = :fingerprint
            AND publication_id IS NULL
            AND lease_expires_at < :now
          """,
      nativeQuery = true)
  int renewExpiredReservation(
      @Param("key") String key,
      @Param("fingerprint") String fingerprint,
      @Param("now") Instant now,
      @Param("leaseExpiresAt") Instant leaseExpiresAt);
}
