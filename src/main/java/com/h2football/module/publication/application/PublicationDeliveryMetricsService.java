package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PublicationDeliveryMetricsService {
  private final PublicationRepository publications;
  private final Clock clock;
  private final double minimumSuccessRate;

  public PublicationDeliveryMetricsService(
      PublicationRepository publications,
      Clock clock,
      @Value("${app.social.publication.operations.minimum-success-rate-percent:95.0}")
          double minimumSuccessRate) {
    if (minimumSuccessRate < 0 || minimumSuccessRate > 100) {
      throw new IllegalArgumentException("Minimum success rate must be between 0 and 100");
    }
    this.publications = publications;
    this.clock = clock;
    this.minimumSuccessRate = minimumSuccessRate;
  }

  public Snapshot snapshot() {
    long published = publications.countByStatus(PublicationStatus.PUBLISHED);
    long failed = publications.countByStatus(PublicationStatus.FAILED);
    long deadLetter = publications.countByStatus(PublicationStatus.DEAD_LETTER);
    long unknown = publications.countByStatus(PublicationStatus.DELIVERY_UNKNOWN);
    long retryWait = publications.countByStatus(PublicationStatus.RETRY_WAIT);
    long sending = publications.countByStatus(PublicationStatus.SENDING);
    Instant now = Instant.now(clock);
    Instant since = now.minus(Duration.ofHours(24));
    long recentPublished =
        publications.countByStatusAndPublishedAtAfter(PublicationStatus.PUBLISHED, since);
    long recentFailed =
        publications.countByStatusAndUpdatedAtAfter(PublicationStatus.FAILED, since);
    long recentDeadLetter =
        publications.countByStatusAndUpdatedAtAfter(PublicationStatus.DEAD_LETTER, since);
    long recentTerminal = recentPublished + recentFailed + recentDeadLetter;
    double successRate =
        recentTerminal == 0 ? 0 : Math.round(recentPublished * 1000.0 / recentTerminal) / 10.0;
    List<Alert> alerts = new ArrayList<>();
    if (deadLetter > 0)
      alerts.add(
          new Alert(
              "DEAD_LETTER_BACKLOG",
              "WARNING",
              deadLetter + " publications require operator recovery"));
    if (unknown > 0)
      alerts.add(
          new Alert(
              "DELIVERY_UNKNOWN",
              "CRITICAL",
              unknown + " publications require provider reconciliation"));
    if (recentTerminal >= 10 && successRate < minimumSuccessRate) {
      alerts.add(
          new Alert(
              "SUCCESS_RATE_BELOW_THRESHOLD",
              "WARNING",
              "24-hour operational success rate is below configured threshold"));
    }
    return new Snapshot(
        published,
        failed,
        retryWait,
        sending,
        unknown,
        deadLetter,
        successRate,
        recentPublished,
        recentFailed,
        recentDeadLetter,
        minimumSuccessRate,
        now,
        List.copyOf(alerts));
  }

  public record Alert(String code, String severity, String message) {}

  public record Snapshot(
      long published,
      long failed,
      long retryWaiting,
      long sending,
      long deliveryUnknown,
      long deadLetter,
      double successRatePercent,
      long publishedLast24Hours,
      long failedLast24Hours,
      long deadLetterLast24Hours,
      double minimumSuccessRatePercent,
      Instant generatedAt,
      List<Alert> alerts) {}
}
