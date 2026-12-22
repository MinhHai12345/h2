package com.h2football.module.publication.application;

import com.h2football.module.content.domain.model.ContentDraftEvidence;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ContentPerformanceIntelligenceService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(30);
  private static final Duration MAX_WINDOW = Duration.ofDays(93);
  private static final Map<String, Set<String>> PILLAR_CLAIMS =
      Map.of(
          "EXPECTED_GOALS", Set.of("home_xg", "away_xg"),
          "FORM_COMPARISON", Set.of("home_form_index", "away_form_index"),
          "OUTCOME_DISTRIBUTION",
              Set.of("home_win_probability", "draw_probability", "away_win_probability"),
          "GOALS_PROFILE", Set.of("both_teams_score_probability"),
          "MATCH_ATTRACTIVENESS", Set.of("match_attractiveness_index"));

  private final PublicationPerformanceSnapshotRepository snapshots;
  private final Clock clock;
  private final int minimumSampleSize;

  public ContentPerformanceIntelligenceService(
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

  public IntelligenceReport report(Instant from, Instant to) {
    Instant now = Instant.now(clock);
    Instant end = to == null ? now : to;
    Instant start = from == null ? end.minus(DEFAULT_WINDOW) : from;
    if (start == null || end == null || !start.isBefore(end) || end.isAfter(now)) {
      throw new IllegalArgumentException(
          "Performance reporting range must be valid and cannot be in the future");
    }
    if (Duration.between(start, end).compareTo(MAX_WINDOW) > 0) {
      throw new IllegalArgumentException("Performance reporting range must not exceed 93 days");
    }

    List<PublicationPerformanceSnapshot> observations =
        snapshots
            .findAllByObservedAtLessThanAndPublicationPublishedAtGreaterThanEqualAndPublicationPublishedAtLessThanOrderByObservedAtDesc(
                end, start, end);
    Map<Long, PublicationPerformanceSnapshot> latest = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot snapshot : observations) {
      latest.putIfAbsent(snapshot.getPublication().getId(), snapshot);
    }

    Map<String, Aggregate> cohorts = new LinkedHashMap<>();
    for (PublicationPerformanceSnapshot snapshot : latest.values()) {
      Publication publication = snapshot.getPublication();
      if (publication.getStatus() != PublicationStatus.PUBLISHED
          || publication.getPublishedAt() == null
          || publication.getPublishedAt().isBefore(start)
          || !publication.getPublishedAt().isBefore(end)) {
        continue;
      }
      Set<String> pillars = classify(publication);
      for (String pillar : pillars) {
        cohorts.computeIfAbsent(pillar, ignored -> new Aggregate()).add(snapshot);
      }
    }

    List<PillarPerformance> results = new ArrayList<>();
    cohorts.forEach(
        (pillar, aggregate) -> results.add(aggregate.toResult(pillar, minimumSampleSize)));
    results.sort(
        Comparator.comparingLong(PillarPerformance::views)
            .reversed()
            .thenComparing(PillarPerformance::pillarType));
    return new IntelligenceReport(start, end, minimumSampleSize, results);
  }

  private Set<String> classify(Publication publication) {
    Set<String> claims = new LinkedHashSet<>();
    for (ContentDraftEvidence evidence : publication.getDraft().getEvidence()) {
      claims.add(evidence.getClaimKey());
    }
    Set<String> pillars = new LinkedHashSet<>();
    PILLAR_CLAIMS.forEach(
        (pillar, keys) -> {
          if (keys.stream().anyMatch(claims::contains)) pillars.add(pillar);
        });
    if (pillars.isEmpty()) pillars.add("UNCLASSIFIED");
    return pillars;
  }

  private static final class Aggregate {
    private long publications;
    private long views;
    private long reactions;
    private long forwards;
    private long comments;

    private void add(PublicationPerformanceSnapshot snapshot) {
      publications++;
      views = Math.addExact(views, snapshot.getViews());
      reactions = Math.addExact(reactions, snapshot.getReactions());
      forwards = Math.addExact(forwards, snapshot.getForwards());
      comments = Math.addExact(comments, snapshot.getComments());
    }

    private PillarPerformance toResult(String pillar, int minimumSampleSize) {
      long interactions = Math.addExact(Math.addExact(reactions, forwards), comments);
      double rate = views == 0 ? 0.0 : Math.round(interactions * 1000.0 / views) / 10.0;
      return new PillarPerformance(
          pillar,
          publications,
          views,
          reactions,
          forwards,
          comments,
          rate,
          minimumSampleSize,
          publications >= minimumSampleSize);
    }
  }

  public record PillarPerformance(
      String pillarType,
      long publicationCount,
      long views,
      long reactions,
      long forwards,
      long comments,
      double interactionRatePercent,
      int minimumSampleSize,
      boolean sampleSizeQualified) {}

  public record IntelligenceReport(
      Instant from, Instant to, int minimumSampleSize, List<PillarPerformance> pillars) {
    public IntelligenceReport {
      pillars = List.copyOf(pillars);
    }
  }
}
