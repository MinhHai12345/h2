package com.h2football.module.publication.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository.ChannelStatusAggregate;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PublicationChannelPerformanceServiceTest {
  private static final Instant FROM = Instant.parse("2026-12-01T00:00:00Z");
  private static final Instant TO = Instant.parse("2026-12-08T00:00:00Z");

  @Mock private PublicationRepository publications;

  private PublicationChannelPerformanceService service;

  @BeforeEach
  void setUp() {
    service = new PublicationChannelPerformanceService(publications);
  }

  @Test
  void aggregatesStatusesAndCalculatesTerminalSuccessRatePerChannel() {
    List<ChannelStatusAggregate> aggregates =
        List.of(
            aggregate("telegram-main", PublicationStatus.PUBLISHED, 6, 8),
            aggregate("telegram-main", PublicationStatus.FAILED, 2, 4),
            aggregate("telegram-main", PublicationStatus.DELIVERY_UNKNOWN, 1, 1),
            aggregate("telegram-main", PublicationStatus.SCHEDULED, 1, 0),
            aggregate("facebook-page", PublicationStatus.PUBLISHED, 3, 3),
            aggregate("facebook-page", PublicationStatus.FAILED, 1, 2));
    when(publications.aggregateChannelPerformance(FROM, TO)).thenReturn(aggregates);

    var report = service.report(FROM, TO);

    assertThat(report.channels()).hasSize(2);
    var telegram = report.channels().get(0);
    assertThat(telegram.channelId()).isEqualTo("telegram-main");
    assertThat(telegram.total()).isEqualTo(10);
    assertThat(telegram.published()).isEqualTo(6);
    assertThat(telegram.failed()).isEqualTo(2);
    assertThat(telegram.deliveryUnknown()).isEqualTo(1);
    assertThat(telegram.scheduled()).isEqualTo(1);
    assertThat(telegram.totalAttempts()).isEqualTo(13);
    assertThat(telegram.averageAttemptsPerPublication()).isEqualTo(1.3);
    assertThat(telegram.terminalSuccessRatePercent()).isEqualTo(75.0);
    assertThat(report.channels().get(1).terminalSuccessRatePercent()).isEqualTo(75.0);
    verify(publications).aggregateChannelPerformance(FROM, TO);
  }

  @Test
  void returnsZeroRateWhenThereAreNoTerminalOutcomes() {
    ChannelStatusAggregate aggregate =
        aggregate("telegram-main", PublicationStatus.DELIVERY_UNKNOWN, 2, 2);
    when(publications.aggregateChannelPerformance(FROM, TO)).thenReturn(List.of(aggregate));

    var result = service.report(FROM, TO).channels().get(0);

    assertThat(result.terminalSuccessRatePercent()).isZero();
    assertThat(result.averageAttemptsPerPublication()).isEqualTo(1.0);
  }

  @Test
  void rejectsInvalidAndOverlongRanges() {
    assertThatThrownBy(() -> service.report(FROM, FROM))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> service.report(FROM, FROM.plusSeconds(94L * 86400)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  private ChannelStatusAggregate aggregate(
      String channelId, PublicationStatus status, long count, long attempts) {
    ChannelStatusAggregate aggregate = mock(ChannelStatusAggregate.class);
    when(aggregate.getChannelId()).thenReturn(channelId);
    when(aggregate.getStatus()).thenReturn(status);
    when(aggregate.getPublicationCount()).thenReturn(count);
    when(aggregate.getTotalAttempts()).thenReturn(attempts);
    return aggregate;
  }
}
