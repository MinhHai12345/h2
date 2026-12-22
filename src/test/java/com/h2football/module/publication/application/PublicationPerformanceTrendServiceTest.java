package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.repository.PublicationRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository.PublicationDailyAggregate;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationPerformanceTrendServiceTest {
  private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant TO = Instant.parse("2026-12-04T00:00:00Z");

  @Mock private PublicationRepository publications;

  private PublicationPerformanceTrendService service;

  @BeforeEach
  void setUp() {
    service = new PublicationPerformanceTrendService(publications);
  }

  @Test
  void buildsDailyAndPerChannelTrendSeries() {
    List<PublicationDailyAggregate> aggregates =
        List.of(
            aggregate("telegram-main", "PUBLISHED", LocalDate.parse("2026-12-01"), 3, 4),
            aggregate("telegram-main", "FAILED", LocalDate.parse("2026-12-01"), 1, 2),
            aggregate("facebook-page", "PUBLISHED", LocalDate.parse("2026-12-02"), 2, 2),
            aggregate("telegram-main", "DELIVERY_UNKNOWN", LocalDate.parse("2026-12-02"), 1, 1));
    when(publications.aggregatePublicationTrends(FROM, TO)).thenReturn(aggregates);

    var report = service.report(FROM, TO);

    assertThat(report.daily()).hasSize(2);
    assertThat(report.daily().get(0).date()).isEqualTo(LocalDate.parse("2026-12-01"));
    assertThat(report.daily().get(0).total()).isEqualTo(4);
    assertThat(report.daily().get(0).published()).isEqualTo(3);
    assertThat(report.daily().get(0).failed()).isEqualTo(1);
    assertThat(report.daily().get(0).totalAttempts()).isEqualTo(6);
    assertThat(report.daily().get(1).deliveryUnknown()).isEqualTo(1);
    assertThat(report.channels()).hasSize(2);
    assertThat(report.channels().get(0).channelId()).isEqualTo("facebook-page");
    assertThat(report.channels().get(1).channelId()).isEqualTo("telegram-main");
    assertThat(report.channels().get(1).daily()).hasSize(2);
    verify(publications).aggregatePublicationTrends(FROM, TO);
  }

  @Test
  void returnsEmptySeriesWhenNoPublicationsExist() {
    when(publications.aggregatePublicationTrends(FROM, TO)).thenReturn(List.of());

    var report = service.report(FROM, TO);

    assertThat(report.daily()).isEmpty();
    assertThat(report.channels()).isEmpty();
  }

  @Test
  void rejectsInvalidAndOverlongRanges() {
    assertThatThrownBy(() -> service.report(FROM, FROM))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(FROM, FROM.plusSeconds(94L * 86400)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private PublicationDailyAggregate aggregate(
      String channelId, String status, LocalDate date, long count, long attempts) {
    PublicationDailyAggregate aggregate = mock(PublicationDailyAggregate.class);
    when(aggregate.getChannelId()).thenReturn(channelId);
    when(aggregate.getStatus()).thenReturn(status);
    when(aggregate.getActivityDate()).thenReturn(date);
    when(aggregate.getPublicationCount()).thenReturn(count);
    when(aggregate.getTotalAttempts()).thenReturn(attempts);
    return aggregate;
  }
}
