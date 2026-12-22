package com.h2football.module.publication.domain.repository;

import com.h2football.module.publication.domain.model.PublicationIdempotencyRecord;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;

public interface PublicationIdempotencyRepository extends JpaRepository<PublicationIdempotencyRecord, Long> {
  @Lock(LockModeType.PESSIMISTIC_WRITE)
  Optional<PublicationIdempotencyRecord> findByIdempotencyKey(String idempotencyKey);
}
