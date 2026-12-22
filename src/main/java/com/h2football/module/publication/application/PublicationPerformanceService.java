package com.h2football.module.publication.application;

import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationPerformanceSource;
import com.h2football.module.publication.domain.model.PublicationStatus;
import com.h2football.module.publication.domain.repository.PublicationPerformanceSnapshotRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PublicationPerformanceService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(30);
  private static final Duration MAX_REPORTING_WINDOW = Duration.ofDays(93);
  private final int minimumSampleSize;

  private final PublicationStateService publications;
  private final PublicationPerformanceSnapshotRepository snapshots;
  private final Clock clock;

  @Autowired
  public PublicationPerformanceService(
      PublicationStateService publications,
      PublicationPerformanceSnapshotRepository snapshots,
      Clock clock,
      @Value("${app.publication.performance.minimum-sample-size:5}") int minimumSampleSize) {
    if (minimumSampleSize < 1 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 1 and 10000");
    }
    this.publications = publications;
    this.snapshots = snapshots;
    this.clock = clock;
    this.minimumSampleSize = minimumSampleSize;
  }

  public PublicationPerformanceService(
      PublicationStateService publications,
      PublicationPerformanceSnapshotRepository snapshots,
      Clock clock) {
    this(publications, snapshots, clock, 5);
  }

  @Transactional
  public PublicationPerformanceSnapshot record(
      Long publicationId,
      Instant observedAt,
      long views,
      long reactions,
      long forwards,
      long comments,
      PublicationPerformanceSource source) {
    if (publicationId == null || publicationId <= 0) {
      throw new IllegalArgumentException("Positive publicationId is required");
    }
    validateMetrics(views, reactions, forwards, comments);
    if (observedAt == null || observedAt.isAfter(Instant.now(clock))) {
      throw new IllegalArgumentException("observedAt must be present and not in the future");
    }
    Publication publication = publications.get(publicationId);
    if (publication.getStatus() != PublicationStatus.PUBLISHED
        || publication.getTelegramMessageId() == null) {
      throw new IllegalStateException("Only confirmed published content can receive metrics");
    }
    PublicationPerformanceSnapshot existing =
        snapshots
            .findByPublicationIdAndObservedAtAndSource(publicationId, observedAt, source)
            .orElse(null);
    if (existing != null) {
      if (existing.getViews() == views
          && existing.getReactions() == reactions
          && existing.getForwards() == forwards
          && existing.getComments() == comments) {
        return existing;
      }
      throw new IllegalStateException(
          "An observation already exists for this timestamp and source");
    }
    return snapshots.save(
        new PublicationPerformanceSnapshot(
            publication, observedAt, views, reactions, forwards, comments, source));
  }

  @Transactional(readOnly = true)
  public PerformanceReport report(Instant from, Instant to) {
    Instant now = Instant.now(clock);
    Instant end = to == null ? now : to;
    Instant start = from == null ? end.minus(DEFAULT_WINDOW) : from;
    if (start.isAfter(end) || end.isAfter(now)) {
      throw new IllegalArgumentException("Performance reporting range is invalid");
    }
    if (Duration.between(start, end).compareTo(MAX_REPORTING_WINDOW) > 0) {
      throw new IllegalArgumentException("Performance reporting range must not exceed 93 days");
    }

    List<PublicationPerformanceSnapshot> observations =
        snapshots.findAllByObservedAtLessThanEqualOrderByObservedAtDesc(end);
    Map<Long, PublicationPerformanceSnapshot> latestByPublication = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot observation : observations) {
      Long publicationId = observation.getPublication().getId();
      latestByPublication.putIfAbsent(publicationId, observation);
    }

    Map<VersionKey, Aggregate> aggregates = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot observation : latestByPublication.values()) {
      Publication publication = observation.getPublication();
      if (publication.getStatus() != PublicationStatus.PUBLISHED
          || publication.getPublishedAt() == null
          || publication.getPublishedAt().isBefore(start)
          || publication.getPublishedAt().isAfter(end)) {
        continue;
      }
      var draft = publication.getDraft();
      VersionKey key = new VersionKey(draft.getModelVersion(), draft.getTemplateVersion());
      aggregates.computeIfAbsent(key, ignored -> new Aggregate()).add(observation);
    }

    List<VersionPerformance> versions = new ArrayList<>();
    aggregates.forEach(
        (key, aggregate) -> versions.add(aggregate.toResult(key, minimumSampleSize)));
    versions.sort(Comparator.comparingLong(VersionPerformance::views).reversed());
    return new PerformanceReport(start, end, versions);
  }

  private void validateMetrics(long views, long reactions, long forwards, long comments) {
    if (views < 0 || reactions < 0 || forwards < 0 || comments < 0) {
      throw new IllegalArgumentException("Performance metrics cannot be negative");
    }
    if (reactions + forwards + comments < 0) {
      throw new IllegalArgumentException("Performance metric total overflowed");
    }
  }

  private record VersionKey(String modelVersion, String templateVersion) {}

  private static final class Aggregate {
    private long publicationCount;
    private long views;
    private long reactions;
    private long forwards;
    private long comments;

    void add(PublicationPerformanceSnapshot snapshot) {
      publicationCount++;
      views = Math.addExact(views, snapshot.getViews());
      reactions = Math.addExact(reactions, snapshot.getReactions());
      forwards = Math.addExact(forwards, snapshot.getForwards());
      comments = Math.addExact(comments, snapshot.getComments());
    }

    VersionPerformance toResult(VersionKey key, int minimumSampleSize) {
      long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
      double engagementRate = views == 0 ? 0.0 : roundOneDecimal(interactions * 100.0 / views);
      return new VersionPerformance(
          key.modelVersion(),
          key.templateVersion(),
          publicationCount,
          views,
          reactions,
          forwards,
          comments,
          engagementRate,
          minimumSampleSize,
          publicationCount >= minimumSampleSize);
    }

    private double roundOneDecimal(double value) {
      return Math.round(value * 10.0) / 10.0;
    }
  }

  public record VersionPerformance(
      String modelVersion,
      String templateVersion,
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified) {}

  public record PerformanceReport(Instant from, Instant to, List<VersionPerformance> versions) {
    public PerformanceReport {
      versions = List.copyOf(versions);
    }
  }
}
