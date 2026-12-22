package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.PublicationIdempotencyRecord;
import com.h2football.module.publication.domain.repository.PublicationIdempotencyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationIdempotencyService {
  private final PublicationIdempotencyRepository records;
  private final Clock clock;

  public PublicationIdempotencyService(PublicationIdempotencyRepository records, Clock clock) {
    this.records = records;
    this.clock = clock;
  }

  @Transactional
  public Reservation reserve(String key, Long draftId, String platform, String destination) {
    if (key == null || key.isBlank() || key.length() > 128) {
      throw new IllegalArgumentException("A valid Idempotency-Key header is required");
    }
    String fingerprint = fingerprint(draftId + "|" + platform + "|" + destination);
    var existing = records.findByIdempotencyKey(key);
    if (existing.isPresent()) {
      var record = existing.get();
      if (!MessageDigest.isEqual(record.getRequestFingerprint().getBytes(StandardCharsets.US_ASCII),
          fingerprint.getBytes(StandardCharsets.US_ASCII))) {
        throw new IdempotencyConflictException();
      }
      return new Reservation(record.getPublicationId(), false);
    }
    try {
      records.saveAndFlush(new PublicationIdempotencyRecord(key, fingerprint, Instant.now(clock)));
      return new Reservation(null, true);
    } catch (DataIntegrityViolationException exception) {
      var record = records.findByIdempotencyKey(key).orElseThrow(() -> exception);
      if (!record.getRequestFingerprint().equals(fingerprint)) throw new IdempotencyConflictException();
      return new Reservation(record.getPublicationId(), false);
    }
  }

  @Transactional
  public void complete(String key, Long publicationId) {
    PublicationIdempotencyRecord record = records.findByIdempotencyKey(key)
        .orElseThrow(() -> new IllegalStateException("Idempotency reservation is missing"));
    record.complete(publicationId);
  }

  private String fingerprint(String value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
          .digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException exception) {
      throw new IllegalStateException("SHA-256 is unavailable", exception);
    }
  }

  public record Reservation(Long publicationId, boolean owner) {}
}
