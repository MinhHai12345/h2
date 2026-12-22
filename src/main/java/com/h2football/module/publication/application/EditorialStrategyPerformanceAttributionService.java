package com.h2football.module.publication.application;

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
public class EditorialStrategyPerformanceAttributionService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(30);
  private static final Duration MAX_WINDOW = Duration.ofDays(93);

  private final PublicationPerformanceSnapshotRepository snapshots;
  private final Clock clock;
  private final int minimumSampleSize;

  public EditorialStrategyPerformanceAttributionService(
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

  public AttributionReport report(Instant from, Instant to) {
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

    Map<AttributionKey, Aggregate> aggregates = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot observation : latestByPublication.values()) {
      Publication publication = observation.getPublication();
      if (publication.getStatus() != PublicationStatus.PUBLISHED
          || publication.getPublishedAt() == null
          || publication.getPublishedAt().isBefore(start)
          || publication.getPublishedAt().isAfter(end)) {
        continue;
      }
      Long profileVersion = publication.getDraft().getStrategyProfileVersion();
      AttributionKey key = new AttributionKey(profileVersion, publication.getChannelId());
      aggregates.computeIfAbsent(key, ignored -> new Aggregate()).add(observation);
    }

    Map<String, Long> qualifiedProfilesByChannel = new LinkedHashMap<>();
    aggregates.forEach(
        (key, aggregate) -> {
          if (key.strategyProfileVersion() != null
              && aggregate.publicationCount >= minimumSampleSize) {
            qualifiedProfilesByChannel.merge(key.channelId(), 1L, Long::sum);
          }
        });

    List<StrategyAttribution> results = new ArrayList<>();
    aggregates.forEach(
        (key, aggregate) -> {
          long qualifiedProfiles = qualifiedProfilesByChannel.getOrDefault(key.channelId(), 0L);
          results.add(
              aggregate.toResult(
                  key,
                  minimumSampleSize,
                  key.strategyProfileVersion() != null
                      && aggregate.publicationCount >= minimumSampleSize
                      && qualifiedProfiles >= 2,
                  qualifiedProfiles));
        });
    results.sort(
        Comparator.comparing(StrategyAttribution::sampleSizeQualified)
            .reversed()
            .thenComparing(StrategyAttribution::interactionRatePercent, Comparator.reverseOrder())
            .thenComparing(StrategyAttribution::publicationCount, Comparator.reverseOrder())
            .thenComparing(StrategyAttribution::channelId)
            .thenComparing(
                StrategyAttribution::strategyProfileVersion,
                Comparator.nullsFirst(Comparator.naturalOrder())));

    return new AttributionReport(
        start,
        end,
        minimumSampleSize,
        results,
        "Kết quả là tương quan quan sát, không chứng minh tác động nhân quả của chiến lược. "
            + "Chỉ so sánh các phiên bản có đủ mẫu trong cùng kênh; nhóm chưa gắn hồ sơ "
            + "được hiển thị làm đường cơ sở tham khảo.");
  }

  private record AttributionKey(Long strategyProfileVersion, String channelId) {}

  private static final class Aggregate {
    private long publicationCount;
    private long views;
    private long reactions;
    private long forwards;
    private long comments;

    private void add(PublicationPerformanceSnapshot snapshot) {
      publicationCount++;
      views = Math.addExact(views, snapshot.getViews());
      reactions = Math.addExact(reactions, snapshot.getReactions());
      forwards = Math.addExact(forwards, snapshot.getForwards());
      comments = Math.addExact(comments, snapshot.getComments());
    }

    private StrategyAttribution toResult(
        AttributionKey key,
        int minimumSampleSize,
        boolean comparisonEligible,
        long qualifiedProfileCount) {
      long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
      double interactionRate = views == 0 ? 0.0 : Math.round(interactions * 1000.0 / views) / 10.0;
      return new StrategyAttribution(
          key.strategyProfileVersion(),
          key.channelId(),
          publicationCount,
          views,
          reactions,
          forwards,
          comments,
          interactionRate,
          minimumSampleSize,
          publicationCount >= minimumSampleSize,
          comparisonEligible,
          qualifiedProfileCount);
    }
  }

  public record StrategyAttribution(
      Long strategyProfileVersion,
      String channelId,
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified,
      boolean comparisonEligible,
      long qualifiedProfileCount) {}

  public record AttributionReport(
      Instant from,
      Instant to,
      int minimumSampleSize,
      List<StrategyAttribution> cohorts,
      String interpretationNote) {
    public AttributionReport {
      cohorts = List.copyOf(cohorts);
    }
  }
}
