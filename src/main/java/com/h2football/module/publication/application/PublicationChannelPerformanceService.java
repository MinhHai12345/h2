package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository.ChannelStatusAggregate;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PublicationChannelPerformanceService {
  private static final Duration MAXIMUM_RANGE = Duration.ofDays(93);

  private final PublicationRepository publications;

  public PublicationChannelPerformanceService(PublicationRepository publications) {
    this.publications = publications;
  }

  public ChannelPerformanceReport report(Instant from, Instant to) {
    validateRange(from, to);
    List<ChannelStatusAggregate> aggregates =
        publications.aggregateChannelPerformance(from, to);
    Map<String, ChannelAccumulator> channels = new java.util.TreeMap<>();
    for (ChannelStatusAggregate aggregate : aggregates) {
      ChannelAccumulator accumulator =
          channels.computeIfAbsent(aggregate.getChannelId(), ignored -> new ChannelAccumulator());
      accumulator.add(
          aggregate.getStatus(),
          aggregate.getPublicationCount(),
          aggregate.getTotalAttempts() == null ? 0L : aggregate.getTotalAttempts());
    }

    List<ChannelPerformance> results = new ArrayList<>();
    channels.forEach(
        (channelId, accumulator) -> results.add(accumulator.toPerformance(channelId)));
    results.sort(
        Comparator.comparingLong(ChannelPerformance::published).reversed()
            .thenComparing(ChannelPerformance::channelId));
    return new ChannelPerformanceReport(from, to, results);
  }

  private void validateRange(Instant from, Instant to) {
    if (from == null || to == null || !from.isBefore(to)) {
      throw new IllegalArgumentException("Performance range must have a start before its end");
    }
    if (Duration.between(from, to).compareTo(MAXIMUM_RANGE) > 0) {
      throw new IllegalArgumentException("Performance range must not exceed 93 days");
    }
  }

  private static final class ChannelAccumulator {
    private final Map<PublicationStatus, Long> counts = new EnumMap<>(PublicationStatus.class);
    private long total;
    private long totalAttempts;

    private void add(PublicationStatus status, long count, long attempts) {
      counts.merge(status, count, Long::sum);
      total += count;
      totalAttempts += attempts;
    }

    private ChannelPerformance toPerformance(String channelId) {
      long published = count(PublicationStatus.PUBLISHED);
      long failed = count(PublicationStatus.FAILED);
      long terminal = published + failed;
      double successRate =
          terminal == 0 ? 0.0 : roundOneDecimal(published * 100.0 / terminal);
      double averageAttempts = total == 0 ? 0.0 : roundTwoDecimals(totalAttempts * 1.0 / total);
      return new ChannelPerformance(
          channelId,
          total,
          count(PublicationStatus.PENDING),
          count(PublicationStatus.SCHEDULED),
          count(PublicationStatus.SENDING),
          published,
          failed,
          count(PublicationStatus.CANCELLED),
          count(PublicationStatus.DELIVERY_UNKNOWN),
          totalAttempts,
          averageAttempts,
          successRate);
    }

    private long count(PublicationStatus status) {
      return counts.getOrDefault(status, 0L);
    }

    private static double roundOneDecimal(double value) {
      return Math.round(value * 10.0) / 10.0;
    }

    private static double roundTwoDecimals(double value) {
      return Math.round(value * 100.0) / 100.0;
    }
  }

  public record ChannelPerformanceReport(
      Instant from, Instant to, List<ChannelPerformance> channels) {
    public ChannelPerformanceReport {
      channels = List.copyOf(channels);
    }
  }

  public record ChannelPerformance(
      String channelId,
      long total,
      long pending,
      long scheduled,
      long sending,
      long published,
      long failed,
      long cancelled,
      long deliveryUnknown,
      long totalAttempts,
      double averageAttemptsPerPublication,
      double terminalSuccessRatePercent) {}
}
