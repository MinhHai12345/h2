package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationDeliveryMetricsServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-22T12:00:00Z");

  @Mock private PublicationRepository publications;

  private PublicationDeliveryMetricsService service;

  @BeforeEach
  void setUp() {
    service = new PublicationDeliveryMetricsService(
        publications, Clock.fixed(NOW, ZoneOffset.UTC), 95.0);
  }

  @Test
  void calculatesSuccessRateFromTrailingTwentyFourHourTerminalDeliveries() {
    when(publications.countByStatus(PublicationStatus.PUBLISHED)).thenReturn(100L);
    when(publications.countByStatus(PublicationStatus.FAILED)).thenReturn(20L);
    when(publications.countByStatus(PublicationStatus.DEAD_LETTER)).thenReturn(5L);
    when(publications.countByStatus(PublicationStatus.DELIVERY_UNKNOWN)).thenReturn(2L);
    when(publications.countByStatus(PublicationStatus.RETRY_WAIT)).thenReturn(3L);
    when(publications.countByStatus(PublicationStatus.SENDING)).thenReturn(1L);
    when(publications.countByStatusAndPublishedAtAfter(
            PublicationStatus.PUBLISHED, NOW.minusSeconds(86_400)))
        .thenReturn(8L);
    when(publications.countByStatusAndUpdatedAtAfter(
            PublicationStatus.FAILED, NOW.minusSeconds(86_400)))
        .thenReturn(1L);
    when(publications.countByStatusAndUpdatedAtAfter(
            PublicationStatus.DEAD_LETTER, NOW.minusSeconds(86_400)))
        .thenReturn(1L);

    PublicationDeliveryMetricsService.Snapshot snapshot = service.snapshot();

    assertThat(snapshot.successRatePercent()).isEqualTo(80.0);
    assertThat(snapshot.publishedLast24Hours()).isEqualTo(8L);
    assertThat(snapshot.failedLast24Hours()).isEqualTo(1L);
    assertThat(snapshot.deadLetterLast24Hours()).isEqualTo(1L);
    assertThat(snapshot.alerts())
        .extracting(PublicationDeliveryMetricsService.Alert::code)
        .contains("SUCCESS_RATE_BELOW_THRESHOLD");
  }

  @Test
  void doesNotRaiseSuccessRateAlertWithInsufficientRecentDeliveries() {
    when(publications.countByStatus(anyStatus())).thenReturn(0L);
    when(publications.countByStatusAndPublishedAtAfter(
            PublicationStatus.PUBLISHED, NOW.minusSeconds(86_400)))
        .thenReturn(4L);
    when(publications.countByStatusAndUpdatedAtAfter(
            PublicationStatus.FAILED, NOW.minusSeconds(86_400)))
        .thenReturn(0L);
    when(publications.countByStatusAndUpdatedAtAfter(
            PublicationStatus.DEAD_LETTER, NOW.minusSeconds(86_400)))
        .thenReturn(0L);

    PublicationDeliveryMetricsService.Snapshot snapshot = service.snapshot();

    assertThat(snapshot.successRatePercent()).isEqualTo(100.0);
    assertThat(snapshot.alerts())
        .extracting(PublicationDeliveryMetricsService.Alert::code)
        .doesNotContain("SUCCESS_RATE_BELOW_THRESHOLD");
  }

  private static PublicationStatus anyStatus() {
    return org.mockito.ArgumentMatchers.any(PublicationStatus.class);
  }
}
