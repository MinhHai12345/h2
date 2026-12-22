package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class PublicationOperationsServiceTest {
  private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");

  @Mock private PublicationRepository publications;

  private PublicationOperationsService service;

  @BeforeEach
  void setUp() {
    service = new PublicationOperationsService(publications, Clock.fixed(NOW, ZoneOffset.UTC), 15);
  }

  @Test
  void reportsPublicationTotalsAndRecentOutcomes() {
    when(publications.count()).thenReturn(15L);
    when(publications.countByStatus(PublicationStatus.PENDING)).thenReturn(2L);
    when(publications.countByStatus(PublicationStatus.RETRY_WAIT)).thenReturn(3L);
    when(publications.countByStatus(PublicationStatus.SENDING)).thenReturn(1L);
    when(publications.countByStatus(PublicationStatus.PUBLISHED)).thenReturn(6L);
    when(publications.countByStatus(PublicationStatus.FAILED)).thenReturn(2L);
    when(publications.countByStatus(PublicationStatus.DELIVERY_UNKNOWN)).thenReturn(1L);
    when(publications.countByStatusAndPublishedAtAfter(
            PublicationStatus.PUBLISHED, NOW.minusSeconds(86400)))
        .thenReturn(3L);
    when(publications.countByStatusAndUpdatedAtAfter(
            PublicationStatus.FAILED, NOW.minusSeconds(86400)))
        .thenReturn(1L);

    PublicationOperationsService.Summary summary = service.summary();

    assertThat(summary.total()).isEqualTo(15);
    assertThat(summary.published()).isEqualTo(6);
    assertThat(summary.retryWaiting()).isEqualTo(3);
    assertThat(summary.deliveryUnknown()).isEqualTo(1);
    assertThat(summary.publishedInLast24Hours()).isEqualTo(3);
    assertThat(summary.failedInLast24Hours()).isEqualTo(1);
    assertThat(summary.terminalSuccessRatePercent()).isEqualTo(75.0);
    assertThat(summary.reportingWindowStart()).isEqualTo(NOW.minusSeconds(86400));
  }

  @Test
  void returnsStaleSendingAndUnknownDeliverySeparately() {
    Publication stale = org.mockito.Mockito.mock(Publication.class);
    Publication unknown = org.mockito.Mockito.mock(Publication.class);
    when(publications.findAllByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            PublicationStatus.SENDING, NOW.minusSeconds(900)))
        .thenReturn(List.of(stale));
    when(publications.findAllByStatusOrderByUpdatedAtAsc(PublicationStatus.DELIVERY_UNKNOWN))
        .thenReturn(List.of(unknown));

    PublicationOperationsService.AttentionQueue queue = service.attentionQueue();

    assertThat(queue.staleSending()).containsExactly(stale);
    assertThat(queue.deliveryUnknown()).containsExactly(unknown);
    assertThat(queue.staleSendingThresholdMinutes()).isEqualTo(15);
  }

  @Test
  void filtersPublicationListByStatus() {
    PageRequest pageable = PageRequest.of(1, 10);
    when(publications.findAllByStatusOrderByUpdatedAtDesc(PublicationStatus.FAILED, pageable))
        .thenReturn(new PageImpl<>(List.of(), pageable, 0));

    assertThat(service.findAll(PublicationStatus.FAILED, pageable).getContent()).isEmpty();
    verify(publications).findAllByStatusOrderByUpdatedAtDesc(PublicationStatus.FAILED, pageable);
  }

  @Test
  void returnsCalendarEventsForValidRange() {
    Instant from = NOW.minusSeconds(86400);
    Instant to = NOW.plusSeconds(86400);
    Publication scheduled = org.mockito.Mockito.mock(Publication.class);
    when(publications.findCalendarEvents(
            List.of(PublicationStatus.SCHEDULED, PublicationStatus.CANCELLED),
            PublicationStatus.PUBLISHED,
            from,
            to,
            PageRequest.of(0, 500)))
        .thenReturn(List.of(scheduled));

    assertThat(service.findCalendarEvents(from, to)).containsExactly(scheduled);
  }

  @Test
  void rejectsInvalidOrOverlongCalendarRange() {
    assertThatThrownBy(() -> service.findCalendarEvents(NOW, NOW))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.findCalendarEvents(NOW, NOW.plusSeconds(94L * 86400)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void rejectsUnsafeStaleThreshold() {
    assertThatThrownBy(() -> new PublicationOperationsService(publications, Clock.systemUTC(), 0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
