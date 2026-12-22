package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.PublicationIdempotencyRecord;
import com.h2football.module.publication.domain.repository.PublicationIdempotencyRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationIdempotencyServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-22T10:00:00Z");
  private static final String KEY = "publication-request-1";

  @Mock private PublicationIdempotencyRepository records;

  private PublicationIdempotencyService service;

  @BeforeEach
  void setUp() {
    service = new PublicationIdempotencyService(records, Clock.fixed(NOW, ZoneOffset.UTC), 120);
  }

  @Test
  void reservesNewKeyWithBoundedLease() {
    String fingerprint = fingerprint("42|FACEBOOK|123");
    PublicationIdempotencyRecord record =
        new PublicationIdempotencyRecord(KEY, fingerprint, NOW, NOW.plusSeconds(120));
    when(records.insertIfAbsent(KEY, fingerprint, NOW, NOW.plusSeconds(120))).thenReturn(1);
    when(records.findByIdempotencyKey(KEY)).thenReturn(Optional.of(record));

    PublicationIdempotencyService.Reservation reservation =
        service.reserve(KEY, 42L, "FACEBOOK", "123");

    assertThat(reservation.owner()).isTrue();
    assertThat(reservation.publicationId()).isNull();
    assertThat(reservation.leaseExpiresAt()).isEqualTo(NOW.plusSeconds(120));
  }

  @Test
  void reclaimsExpiredReservationForSameRequestAfterProcessFailure() {
    String fingerprint = fingerprint("42|FACEBOOK|123");
    PublicationIdempotencyRecord record =
        new PublicationIdempotencyRecord(
            KEY, fingerprint, NOW.minusSeconds(300), NOW.plusSeconds(120));
    when(records.insertIfAbsent(KEY, fingerprint, NOW, NOW.plusSeconds(120))).thenReturn(0);
    when(records.renewExpiredReservation(KEY, fingerprint, NOW, NOW.plusSeconds(120)))
        .thenReturn(1);
    when(records.findByIdempotencyKey(KEY)).thenReturn(Optional.of(record));

    PublicationIdempotencyService.Reservation reservation =
        service.reserve(KEY, 42L, "FACEBOOK", "123");

    assertThat(reservation.owner()).isTrue();
    verify(records).renewExpiredReservation(KEY, fingerprint, NOW, NOW.plusSeconds(120));
  }

  @Test
  void rejectsReuseOfKeyWithDifferentRequestFingerprint() {
    String originalFingerprint = fingerprint("42|FACEBOOK|123");
    PublicationIdempotencyRecord record =
        new PublicationIdempotencyRecord(KEY, originalFingerprint, NOW, NOW.plusSeconds(120));
    when(records.insertIfAbsent(KEY, fingerprint("42|TELEGRAM|123"), NOW, NOW.plusSeconds(120)))
        .thenReturn(0);
    when(records.renewExpiredReservation(
            KEY, fingerprint("42|TELEGRAM|123"), NOW, NOW.plusSeconds(120)))
        .thenReturn(0);
    when(records.findByIdempotencyKey(KEY)).thenReturn(Optional.of(record));

    assertThatThrownBy(() -> service.reserve(KEY, 42L, "TELEGRAM", "123"))
        .isInstanceOf(IdempotencyConflictException.class);
  }

  @Test
  void keepsAnUnexpiredReservationOwnedByTheOriginalRequest() {
    String fingerprint = fingerprint("42|FACEBOOK|123");
    PublicationIdempotencyRecord record =
        new PublicationIdempotencyRecord(KEY, fingerprint, NOW, NOW.plusSeconds(120));
    when(records.insertIfAbsent(KEY, fingerprint, NOW, NOW.plusSeconds(120))).thenReturn(0);
    when(records.renewExpiredReservation(KEY, fingerprint, NOW, NOW.plusSeconds(120)))
        .thenReturn(0);
    when(records.findByIdempotencyKey(KEY)).thenReturn(Optional.of(record));

    PublicationIdempotencyService.Reservation reservation =
        service.reserve(KEY, 42L, "FACEBOOK", "123");

    assertThat(reservation.owner()).isFalse();
    assertThat(reservation.publicationId()).isNull();
  }

  private static String fingerprint(String value) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception exception) {
      throw new IllegalStateException(exception);
    }
  }
}
