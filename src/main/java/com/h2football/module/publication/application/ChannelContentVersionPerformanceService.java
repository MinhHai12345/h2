package com.h2football.module.publication.application;

import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChannelContentVersionPerformanceService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(30);
  private static final Duration MAX_WINDOW = Duration.ofDays(93);

  private final PublicationPerformanceSnapshotRepository snapshots;
  private final Clock clock;
  private final int minimumSampleSize;

  public ChannelContentVersionPerformanceService(
      PublicationPerformanceSnapshotRepository snapshots,
      Clock clock,
      @Value("${app.publication.performance.minimum-sample-size:5}") int minimumSampleSize) {
    if (minimumSampleSize < 1 || minimumSampleSize > 10000) {
      throw new IllegalArgumentException("minimumSampleSize must be between 1 and 10000");
    }
    this.snapshots = snapshots;
    this.clock = clock;
    this.minimumSampleSize = minimumSampleSize;
  }

  public VersionComparisonReport report(Instant from, Instant to) {
    Instant now = Instant.now(clock);
    Instant end = to == null ? now : to;
    Instant start = from == null ? end.minus(DEFAULT_WINDOW) : from;
    if (start.isAfter(end) || end.isAfter(now)) {
      throw new IllegalArgumentException("Performance reporting range is invalid");
    }
    if (Duration.between(start, end).compareTo(MAX_WINDOW) > 0) {
      throw new IllegalArgumentException("Performance reporting range must not exceed 93 days");
    }

    List<PublicationPerformanceSnapshot> observations =
        snapshots
            .findAllByObservedAtLessThanEqualAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanEqualOrderByObservedAtDesc(
                end, start, end);
    Map<Long, PublicationPerformanceSnapshot> latestByPublication = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot observation : observations) {
      latestByPublication.putIfAbsent(observation.getPublication().getId(), observation);
    }

    Map<VariantKey, Aggregate> aggregates = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot observation : latestByPublication.values()) {
      Publication publication = observation.getPublication();
      if (publication.getStatus() != PublicationStatus.PUBLISHED
          || publication.getPublishedAt() == null
          || publication.getPublishedAt().isBefore(start)
          || publication.getPublishedAt().isAfter(end)) {
        continue;
      }
      ContentDraft draft = publication.getDraft();
      VariantKey key =
          new VariantKey(
              publication.getChannelId(),
              draft.getModelVersion(),
              draft.getTemplateVersion(),
              draft.getRevision());
      aggregates.computeIfAbsent(key, ignored -> new Aggregate()).add(observation);
    }

    Map<ComparisonKey, Long> qualifiedVariantCounts = new LinkedHashMap<>();
    aggregates.forEach(
        (key, aggregate) -> {
          if (aggregate.publicationCount >= minimumSampleSize) {
            qualifiedVariantCounts.merge(key.comparisonKey(), 1L, Long::sum);
          }
        });

    List<VersionVariant> variants = new ArrayList<>();
    aggregates.forEach(
        (key, aggregate) -> {
          long qualifiedCount = qualifiedVariantCounts.getOrDefault(key.comparisonKey(), 0L);
          variants.add(
              aggregate.toResult(key, minimumSampleSize, qualifiedCount >= 2, qualifiedCount));
        });
    variants.sort(
        Comparator.comparing(VersionVariant::sampleSizeQualified)
            .reversed()
            .thenComparing(VersionVariant::interactionRatePercent, Comparator.reverseOrder())
            .thenComparing(VersionVariant::views, Comparator.reverseOrder())
            .thenComparing(VersionVariant::channelId)
            .thenComparing(VersionVariant::modelVersion)
            .thenComparing(VersionVariant::templateVersion)
            .thenComparingInt(VersionVariant::revision));

    return new VersionComparisonReport(start, end, minimumSampleSize, variants);
  }

  private record ComparisonKey(String channelId, String modelVersion, String templateVersion) {}

  private record VariantKey(
      String channelId, String modelVersion, String templateVersion, int revision) {
    ComparisonKey comparisonKey() {
      return new ComparisonKey(channelId, modelVersion, templateVersion);
    }
  }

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

    VersionVariant toResult(
        VariantKey key,
        int minimumSampleSize,
        boolean comparisonEligible,
        long qualifiedVariantCount) {
      long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
      double rate = views == 0 ? 0.0 : Math.round(interactions * 1000.0 / views) / 10.0;
      return new VersionVariant(
          key.channelId(),
          key.modelVersion(),
          key.templateVersion(),
          key.revision(),
          publicationCount,
          views,
          reactions,
          forwards,
          comments,
          rate,
          minimumSampleSize,
          publicationCount >= minimumSampleSize,
          comparisonEligible,
          qualifiedVariantCount);
    }
  }

  public record VersionVariant(
      String channelId,
      String modelVersion,
      String templateVersion,
      int revision,
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified,
      boolean comparisonEligible,
      long qualifiedVariantCount) {}

  public record VersionComparisonReport(
      Instant from, Instant to, int minimumSampleSize, List<VersionVariant> variants) {
    public VersionComparisonReport {
      variants = List.copyOf(variants);
    }
  }
}
