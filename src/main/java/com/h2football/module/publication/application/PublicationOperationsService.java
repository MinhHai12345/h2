package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PublicationOperationsService {
  private static final Duration REPORTING_WINDOW = Duration.ofHours(24);

  private final PublicationRepository publications;
  private final Clock clock;
  private final long staleSendingMinutes;

  public PublicationOperationsService(
      PublicationRepository publications,
      Clock clock,
      @Value("${app.publication.operations.stale-sending-minutes:15}")
          long staleSendingMinutes) {
    if (staleSendingMinutes < 1 || staleSendingMinutes > 1440) {
      throw new IllegalArgumentException(
          "staleSendingMinutes must be between 1 and 1440");
    }
    this.publications = publications;
    this.clock = clock;
    this.staleSendingMinutes = staleSendingMinutes;
  }

  public Summary summary() {
    Instant since = Instant.now(clock).minus(REPORTING_WINDOW);
    long published = publications.countByStatus(PublicationStatus.PUBLISHED);
    long failed = publications.countByStatus(PublicationStatus.FAILED);
    long terminal = published + failed;
    double successRate = terminal == 0 ? 0.0 : roundOneDecimal(published * 100.0 / terminal);

    return new Summary(
        publications.count(),
        publications.countByStatus(PublicationStatus.PENDING),
        publications.countByStatus(PublicationStatus.SENDING),
        publications.countByStatus(PublicationStatus.RETRY_WAIT),
        published,
        failed,
        publications.countByStatus(PublicationStatus.DELIVERY_UNKNOWN),
        publications.countByStatusAndPublishedAtAfter(PublicationStatus.PUBLISHED, since),
        publications.countByStatusAndUpdatedAtAfter(PublicationStatus.FAILED, since),
        successRate,
        since);
  }

  public Page<Publication> findAll(PublicationStatus status, Pageable pageable) {
    if (pageable == null) {
      throw new IllegalArgumentException("Pageable is required");
    }
    return status == null
        ? publications.findAllByOrderByUpdatedAtDesc(pageable)
        : publications.findAllByStatusOrderByUpdatedAtDesc(status, pageable);
  }

  public AttentionQueue attentionQueue() {
    Instant now = Instant.now(clock);
    Instant staleBefore = now.minus(Duration.ofMinutes(staleSendingMinutes));
    List<Publication> staleSending =
        publications.findAllByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            PublicationStatus.SENDING, staleBefore);
    List<Publication> deliveryUnknown =
        publications.findAllByStatusOrderByUpdatedAtAsc(PublicationStatus.DELIVERY_UNKNOWN);
    return new AttentionQueue(staleSendingMinutes, staleSending, deliveryUnknown);
  }

  public List<Publication> findCalendarEvents(Instant from, Instant to) {
    if (from == null || to == null || !from.isBefore(to)) {
      throw new IllegalArgumentException("Calendar range must have a valid start before end");
    }
    if (Duration.between(from, to).compareTo(Duration.ofDays(93)) > 0) {
      throw new IllegalArgumentException("Calendar range must not exceed 93 days");
    }
    return publications.findCalendarEvents(
        List.of(PublicationStatus.SCHEDULED, PublicationStatus.CANCELLED),
        PublicationStatus.PUBLISHED,
        from,
        to,
        org.springframework.data.domain.PageRequest.of(0, 500));
  }

  public Dashboard dashboard() {
    Instant now = Instant.now(clock);
    Instant windowEnd = now.plus(Duration.ofDays(7));
    List<Publication> events = findCalendarEvents(now, windowEnd);
    Map<LocalDate, DailyActivity> daily = new TreeMap<>();
    for (Publication publication : events) {
      Instant eventAt =
          publication.getStatus() == PublicationStatus.PUBLISHED
              ? publication.getPublishedAt()
              : publication.getScheduledAt();
      if (eventAt == null) {
        continue;
      }
      LocalDate date = eventAt.atZone(ZoneOffset.UTC).toLocalDate();
      DailyActivity current =
          daily.getOrDefault(date, new DailyActivity(date, 0, 0, 0));
      daily.put(
          date,
          switch (publication.getStatus()) {
            case SCHEDULED ->
                new DailyActivity(
                    date, current.scheduled() + 1, current.published(), current.cancelled());
            case PUBLISHED ->
                new DailyActivity(
                    date, current.scheduled(), current.published() + 1, current.cancelled());
            case CANCELLED ->
                new DailyActivity(
                    date, current.scheduled(), current.published(), current.cancelled() + 1);
            default -> current;
          });
    }
    return new Dashboard(
        summary(), attentionQueue(), events, List.copyOf(daily.values()), now, windowEnd);
  }

  private double roundOneDecimal(double value) {
    return Math.round(value * 10.0) / 10.0;
  }

  public record Dashboard(
      Summary summary,
      AttentionQueue attention,
      List<Publication> events,
      List<DailyActivity> dailyActivity,
      Instant windowStart,
      Instant windowEnd) {
    public Dashboard {
      events = List.copyOf(events);
      dailyActivity = List.copyOf(dailyActivity);
    }
  }

  public record DailyActivity(
      LocalDate date, long scheduled, long published, long cancelled) {}

  public record Summary(
      long total,
      long pending,
      long sending,
      long retryWaiting,
      long published,
      long failed,
      long deliveryUnknown,
      long publishedInLast24Hours,
      long failedInLast24Hours,
      double terminalSuccessRatePercent,
      Instant reportingWindowStart) {}

  public record AttentionQueue(
      long staleSendingThresholdMinutes,
      List<Publication> staleSending,
      List<Publication> deliveryUnknown) {
    public AttentionQueue {
      staleSending = List.copyOf(staleSending);
      deliveryUnknown = List.copyOf(deliveryUnknown);
    }
  }
}
