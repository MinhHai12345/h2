package com.h2football.module.content.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class EditorialOpportunityApplicationService {
  private static final Duration DEFAULT_WINDOW = Duration.ofDays(7);
  private static final Duration MAX_WINDOW = Duration.ofDays(31);
  private static final int DEFAULT_LIMIT = 20;
  private static final int MAX_LIMIT = 100;
  private static final int MAX_CANDIDATES = 1000;
  private static final BigDecimal HIGH_ATTRACTIVENESS = BigDecimal.valueOf(75);
  private static final BigDecimal MEDIUM_ATTRACTIVENESS = BigDecimal.valueOf(50);
  private static final BigDecimal MAX_SCORE = BigDecimal.valueOf(100);
  private static final BigDecimal ATTRACTIVENESS_WEIGHT = BigDecimal.valueOf(0.65);
  private static final BigDecimal KICKOFF_URGENCY_WEIGHT = BigDecimal.valueOf(0.35);

  private final MatchAnalyticsRepository analytics;
  private final ContentDraftRepository drafts;
  private final Clock clock;

  public EditorialOpportunityApplicationService(
      MatchAnalyticsRepository analytics, ContentDraftRepository drafts, Clock clock) {
    this.analytics = analytics;
    this.drafts = drafts;
    this.clock = clock;
  }

  public List<EditorialOpportunity> findOpportunities(
      Provider provider, Instant from, Instant to, Integer requestedLimit) {
    if (provider == null) {
      throw new IllegalArgumentException("provider is required");
    }

    Instant now = Instant.now(clock);
    Instant start = from == null ? now : from;
    Instant end = to == null ? start.plus(DEFAULT_WINDOW) : to;
    int limit = requestedLimit == null ? DEFAULT_LIMIT : requestedLimit;

    if (start.isBefore(now)
        || !end.isAfter(start)
        || Duration.between(start, end).compareTo(MAX_WINDOW) > 0) {
      throw new IllegalArgumentException(
          "Opportunity window must be in the future and no longer than 31 days");
    }
    if (limit < 1 || limit > MAX_LIMIT) {
      throw new IllegalArgumentException("limit must be between 1 and 100");
    }

    List<MatchAnalytics> candidates =
        analytics
            .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
                provider,
                MatchAnalyticsStatus.READY,
                start,
                end,
                PageRequest.of(0, MAX_CANDIDATES));
    if (candidates.isEmpty()) {
      return List.of();
    }

    List<Long> matchIds =
        candidates.stream().map(item -> item.getMatch().getId()).distinct().toList();
    Map<DraftKey, ContentDraft> latestDrafts = loadLatestDrafts(matchIds, provider, candidates);
    List<EditorialOpportunity> opportunities =
        candidates.stream()
            .map(
                item ->
                    toOpportunity(
                        item,
                        latestDrafts.get(
                            new DraftKey(item.getMatch().getId(), item.getModelVersion())),
                        now))
            .sorted(
                Comparator.comparing(EditorialOpportunity::editorialPriorityScore)
                    .reversed()
                    .thenComparing(EditorialOpportunity::kickoffAt)
                    .thenComparing(EditorialOpportunity::matchId))
            .limit(limit)
            .toList();
    return opportunities;
  }

  private Map<DraftKey, ContentDraft> loadLatestDrafts(
      List<Long> matchIds, Provider provider, List<MatchAnalytics> candidates) {
    Map<DraftKey, ContentDraft> latestByMatchAndModel = new LinkedHashMap<>();
    for (ContentDraft draft :
        drafts.findAllByMatchIdInAndProviderAndModelVersionInAndTemplateVersionOrderByRevisionDesc(
            matchIds,
            provider,
            candidates.stream().map(MatchAnalytics::getModelVersion).distinct().toList(),
            ContentDraftApplicationService.TEMPLATE_VERSION)) {
      DraftKey key = new DraftKey(draft.getMatch().getId(), draft.getModelVersion());
      latestByMatchAndModel.putIfAbsent(key, draft);
    }
    return latestByMatchAndModel;
  }

  private EditorialOpportunity toOpportunity(
      MatchAnalytics item, ContentDraft latestDraft, Instant now) {
    var match = item.getMatch();
    BigDecimal mai = item.getMatchAttractivenessIndex();
    String attractivenessBand = attractivenessBand(mai);
    String nextAction = nextAction(latestDraft);
    long minutesUntilKickoff = Math.max(0, Duration.between(now, match.getKickoffAt()).toMinutes());
    BigDecimal priorityScore = priorityScore(mai, minutesUntilKickoff);
    List<String> priorityReasons = priorityReasons(mai, minutesUntilKickoff, latestDraft);

    return new EditorialOpportunity(
        match.getId(),
        match.getSeason().getLeague().getName(),
        match.getHomeTeam().getName(),
        match.getAwayTeam().getName(),
        match.getKickoffAt(),
        item.getProvider(),
        item.getModelVersion(),
        item.getComputedAt(),
        mai,
        attractivenessBand,
        minutesUntilKickoff,
        latestDraft == null ? null : latestDraft.getId(),
        latestDraft == null ? null : latestDraft.getStatus(),
        latestDraft == null ? 0 : latestDraft.getRevision(),
        nextAction,
        priorityScore,
        priorityReasons);
  }

  private record DraftKey(Long matchId, String modelVersion) {}

  private BigDecimal priorityScore(BigDecimal mai, long minutesUntilKickoff) {
    BigDecimal attractiveness =
        mai == null ? BigDecimal.ZERO : mai.max(BigDecimal.ZERO).min(MAX_SCORE);
    BigDecimal urgency = BigDecimal.valueOf(kickoffUrgencyScore(minutesUntilKickoff));
    return attractiveness
        .multiply(ATTRACTIVENESS_WEIGHT)
        .add(urgency.multiply(KICKOFF_URGENCY_WEIGHT))
        .setScale(1, RoundingMode.HALF_UP);
  }

  private int kickoffUrgencyScore(long minutesUntilKickoff) {
    if (minutesUntilKickoff <= 6 * 60) return 100;
    if (minutesUntilKickoff <= 24 * 60) return 90;
    if (minutesUntilKickoff <= 48 * 60) return 75;
    if (minutesUntilKickoff <= 72 * 60) return 60;
    if (minutesUntilKickoff <= 7 * 24 * 60) return 40;
    return 20;
  }

  private List<String> priorityReasons(
      BigDecimal mai, long minutesUntilKickoff, ContentDraft draft) {
    List<String> reasons = new ArrayList<>();
    if (mai == null) {
      reasons.add("MATCH_ATTRACTIVENESS_UNAVAILABLE");
    } else if (mai.compareTo(HIGH_ATTRACTIVENESS) >= 0) {
      reasons.add("HIGH_MATCH_ATTRACTIVENESS");
    } else if (mai.compareTo(MEDIUM_ATTRACTIVENESS) >= 0) {
      reasons.add("MEDIUM_MATCH_ATTRACTIVENESS");
    }
    if (minutesUntilKickoff <= 24 * 60) {
      reasons.add("KICKOFF_WITHIN_24_HOURS");
    } else if (minutesUntilKickoff <= 72 * 60) {
      reasons.add("KICKOFF_WITHIN_72_HOURS");
    }
    if (draft == null) {
      reasons.add("CONTENT_DRAFT_REQUIRED");
    } else if (draft.getStatus() == ContentDraftStatus.APPROVED) {
      reasons.add("APPROVED_DRAFT_READY");
    } else if (draft.getStatus() == ContentDraftStatus.BLOCKED_INSUFFICIENT_DATA) {
      reasons.add("WAITING_FOR_DATA_COMPLETENESS");
    } else {
      reasons.add("DRAFT_REQUIRES_EDITORIAL_ACTION");
    }
    if (reasons.isEmpty()) reasons.add("STANDARD_EDITORIAL_OPPORTUNITY");
    return List.copyOf(reasons);
  }

  private String attractivenessBand(BigDecimal mai) {
    if (mai == null) return "UNAVAILABLE";
    if (mai.compareTo(HIGH_ATTRACTIVENESS) >= 0) return "HIGH";
    if (mai.compareTo(MEDIUM_ATTRACTIVENESS) >= 0) return "MEDIUM";
    return "STANDARD";
  }

  private String nextAction(ContentDraft draft) {
    if (draft == null) return "GENERATE_DRAFT";
    ContentDraftStatus status = draft.getStatus();
    return switch (status) {
      case GENERATED -> "SUBMIT_FOR_REVIEW";
      case NEEDS_REVIEW -> "EDITORIAL_REVIEW";
      case APPROVED -> "PUBLISH_APPROVED_DRAFT";
      case REJECTED -> "GENERATE_NEW_REVISION";
      case BLOCKED_INSUFFICIENT_DATA -> "WAIT_FOR_DATA";
    };
  }

  public record EditorialOpportunity(
      Long matchId,
      String league,
      String homeTeam,
      String awayTeam,
      Instant kickoffAt,
      Provider provider,
      String modelVersion,
      Instant analyticsComputedAt,
      BigDecimal matchAttractivenessIndex,
      String attractivenessBand,
      long minutesUntilKickoff,
      Long latestDraftId,
      ContentDraftStatus latestDraftStatus,
      int latestDraftRevision,
      String nextAction,
      BigDecimal editorialPriorityScore,
      List<String> priorityReasons) {
    public EditorialOpportunity {
      priorityReasons = List.copyOf(priorityReasons);
    }
  }
}
