package com.h2football.module.content.application;

import com.h2football.module.analytics.domain.model.MatchAnalytics;
import com.h2football.module.analytics.domain.model.MatchAnalyticsStatus;
import com.h2football.module.analytics.domain.repository.MatchAnalyticsRepository;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.identity.domain.model.Provider;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
  private static final BigDecimal HIGH_ATTRACTIVENESS = BigDecimal.valueOf(75);
  private static final BigDecimal MEDIUM_ATTRACTIVENESS = BigDecimal.valueOf(50);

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

    if (start.isBefore(now) || !end.isAfter(start) || Duration.between(start, end).compareTo(MAX_WINDOW) > 0) {
      throw new IllegalArgumentException("Opportunity window must be in the future and no longer than 31 days");
    }
    if (limit < 1 || limit > MAX_LIMIT) {
      throw new IllegalArgumentException("limit must be between 1 and 100");
    }

    return analytics
        .findAllByProviderAndStatusAndMatchKickoffAtBetweenOrderByMatchAttractivenessIndexDescMatchKickoffAtAsc(
            provider,
            MatchAnalyticsStatus.READY,
            start,
            end,
            PageRequest.of(0, limit))
        .stream()
        .map(item -> toOpportunity(item, now))
        .toList();
  }

  private EditorialOpportunity toOpportunity(MatchAnalytics item, Instant now) {
    var match = item.getMatch();
    ContentDraft latestDraft =
        drafts
            .findFirstByMatchIdAndProviderAndModelVersionAndTemplateVersionOrderByRevisionDesc(
                match.getId(),
                item.getProvider(),
                item.getModelVersion(),
                ContentDraftApplicationService.TEMPLATE_VERSION)
            .orElse(null);

    BigDecimal mai = item.getMatchAttractivenessIndex();
    String attractivenessBand = attractivenessBand(mai);
    String nextAction = nextAction(latestDraft);
    long minutesUntilKickoff = Math.max(0, Duration.between(now, match.getKickoffAt()).toMinutes());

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
        nextAction);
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
      String nextAction) {}
}
