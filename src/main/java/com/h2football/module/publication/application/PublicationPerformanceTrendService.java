package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import com.h2football.module.publication.domain.repository.PublicationRepository.PublicationDailyAggregate;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PublicationPerformanceTrendService {
  private static final Duration MAXIMUM_RANGE = Duration.ofDays(93);

  private final PublicationRepository publications;

  public PublicationPerformanceTrendService(PublicationRepository publications) {
    this.publications = publications;
  }

  public PerformanceTrendReport report(Instant from, Instant to) {
    validateRange(from, to);
    List<PublicationDailyAggregate> aggregates =
        publications.aggregatePublicationTrends(from, to);

    Map<LocalDate, Counter> daily = new TreeMap<>();
    Map<String, Map<LocalDate, Counter>> channels = new TreeMap<>();
    for (PublicationDailyAggregate aggregate : aggregates) {
      PublicationStatus status = PublicationStatus.valueOf(aggregate.getStatus());
      long count = aggregate.getPublicationCount();
      long attempts = aggregate.getTotalAttempts() == null ? 0L : aggregate.getTotalAttempts();
      daily.computeIfAbsent(aggregate.getActivityDate(), ignored -> new Counter())
          .add(status, count, attempts);
      channels
          .computeIfAbsent(aggregate.getChannelId(), ignored -> new TreeMap<>())
          .computeIfAbsent(aggregate.getActivityDate(), ignored -> new Counter())
          .add(status, count, attempts);
    }

    List<DailyTrend> dailyTrends = new ArrayList<>();
    daily.forEach((date, counter) -> dailyTrends.add(counter.toDailyTrend(date)));
    List<ChannelTrend> channelTrends = new ArrayList<>();
    channels.forEach(
        (channelId, points) -> {
          List<DailyTrend> channelPoints = new ArrayList<>();
          points.forEach(
              (date, counter) -> channelPoints.add(counter.toDailyTrend(date)));
          channelTrends.add(new ChannelTrend(channelId, channelPoints));
        });
    return new PerformanceTrendReport(from, to, dailyTrends, channelTrends);
  }

  private void validateRange(Instant from, Instant to) {
    if (from == null || to == null || !from.isBefore(to)) {
      throw new IllegalArgumentException("Trend range must have a start before its end");
    }
    if (Duration.between(from, to).compareTo(MAXIMUM_RANGE) > 0) {
      throw new IllegalArgumentException("Trend range must not exceed 93 days");
    }
  }

  private static final class Counter {
    private long total;
    private long pending;
    private long scheduled;
    private long sending;
    private long published;
    private long failed;
    private long cancelled;
    private long deliveryUnknown;
    private long attempts;

    private void add(PublicationStatus status, long count, long attemptCount) {
      total += count;
      attempts += attemptCount;
      switch (status) {
        case PENDING -> pending += count;
        case SCHEDULED -> scheduled += count;
        case SENDING -> sending += count;
        case PUBLISHED -> published += count;
        case FAILED -> failed += count;
        case CANCELLED -> cancelled += count;
        case DELIVERY_UNKNOWN -> deliveryUnknown += count;
      }
    }

    private DailyTrend toDailyTrend(LocalDate date) {
      return new DailyTrend(
          date,
          total,
          pending,
          scheduled,
          sending,
          published,
          failed,
          cancelled,
          deliveryUnknown,
          attempts);
    }
  }

  public record PerformanceTrendReport(
      Instant from, Instant to, List<DailyTrend> daily, List<ChannelTrend> channels) {
    public PerformanceTrendReport {
      daily = List.copyOf(daily);
      channels = List.copyOf(channels);
    }
  }

  public record ChannelTrend(String channelId, List<DailyTrend> daily) {
    public ChannelTrend {
      daily = List.copyOf(daily);
    }
  }

  public record DailyTrend(
      LocalDate date,
      long total,
      long pending,
      long scheduled,
      long sending,
      long published,
      long failed,
      long cancelled,
      long deliveryUnknown,
      long totalAttempts) {}
}
