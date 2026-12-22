package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.PublicationIdempotencyRecord;
import com.h2football.module.publication.domain.repository.PublicationIdempotencyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationIdempotencyService {
  private final PublicationIdempotencyRepository records;
  private final Clock clock;
  private final Duration reservationLease;

  public PublicationIdempotencyService(
      PublicationIdempotencyRepository records,
      Clock clock,
      @Value("${app.social.publication.idempotency.reservation-lease-seconds:120}")
          long reservationLeaseSeconds) {
    if (reservationLeaseSeconds < 30 || reservationLeaseSeconds > 900) {
      throw new IllegalArgumentException("Idempotency reservation lease must be 30-900 seconds");
    }
    this.records = records;
    this.clock = clock;
    this.reservationLease = Duration.ofSeconds(reservationLeaseSeconds);
  }

  @Transactional
  public Reservation reserve(String key, Long draftId, String platform, String destination) {
    if (key == null || key.isBlank() || key.length() > 128) {
      throw new IllegalArgumentException("A valid Idempotency-Key header is required");
    }
    if (draftId == null
        || draftId <= 0
        || platform == null
        || platform.isBlank()
        || destination == null
        || destination.isBlank()) {
      throw new IllegalArgumentException("Publication request identity is incomplete");
    }

    Instant now = Instant.now(clock);
    Instant leaseExpiresAt = now.plus(reservationLease);
    String fingerprint = fingerprint(draftId + "|" + platform + "|" + destination.trim());
    int inserted = records.insertIfAbsent(key, fingerprint, now, leaseExpiresAt);
    int reclaimed =
        inserted == 0 ? records.renewExpiredReservation(key, fingerprint, now, leaseExpiresAt) : 0;

    PublicationIdempotencyRecord record =
        records
            .findByIdempotencyKey(key)
            .orElseThrow(
                () -> new IllegalStateException("Idempotency reservation could not be loaded"));
    if (!MessageDigest.isEqual(
        record.getRequestFingerprint().getBytes(StandardCharsets.US_ASCII),
        fingerprint.getBytes(StandardCharsets.US_ASCII))) {
      throw new IdempotencyConflictException();
    }
    return new Reservation(
        record.getPublicationId(), inserted == 1 || reclaimed == 1, record.getLeaseExpiresAt());
  }

  @Transactional
  public void release(String key) {
    records.deleteByIdempotencyKey(key);
  }

  @Transactional
  public void complete(String key, Long publicationId) {
    PublicationIdempotencyRecord record =
        records
            .findByIdempotencyKey(key)
            .orElseThrow(() -> new IllegalStateException("Idempotency reservation is missing"));
    record.complete(publicationId);
  }

  private String fingerprint(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  public record Reservation(Long publicationId, boolean owner, Instant leaseExpiresAt) {}
}
