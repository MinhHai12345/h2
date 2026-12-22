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
  @Query(value = """
      INSERT IGNORE INTO publication_idempotency
        (idempotency_key, request_fingerprint, created_at, updated_at)
      VALUES (:key, :fingerprint, :createdAt, :createdAt)
      """, nativeQuery = true)
  int insertIfAbsent(@Param("key") String key, @Param("fingerprint") String fingerprint,
      @Param("createdAt") Instant createdAt);
}
