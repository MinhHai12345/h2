package com.h2football.module.publication.application;

import com.h2football.module.content.application.ContentDraftNotFoundException;
import com.h2football.module.content.application.ContentDraftReadinessService;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.domain.model.Publication;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;

@Service
public class MultiPlatformPublicationService {
  private static final Logger log = LoggerFactory.getLogger(MultiPlatformPublicationService.class);

  private final ContentDraftRepository drafts;
  private final ContentDraftReadinessService readiness;
  private final PublicationStateService state;
  private final PublicationChannelAdapterRegistry adapters;
  private final ChannelContentFormatter formatter;
  private final PublicationRetryPolicy retryPolicy;
  private final Clock clock;
  private final PublicationDeadLetterService deadLetters;
  private final PublicationAuditService audit;

  @Autowired
  public MultiPlatformPublicationService(
      ContentDraftRepository drafts,
      ContentDraftReadinessService readiness,
      PublicationStateService state,
      PublicationChannelAdapterRegistry adapters,
      ChannelContentFormatter formatter,
      PublicationRetryPolicy retryPolicy,
      Clock clock,
      PublicationDeadLetterService deadLetters,
      PublicationAuditService audit) {
    this.drafts = drafts;
    this.readiness = readiness;
    this.state = state;
    this.adapters = adapters;
    this.formatter = formatter;
    this.retryPolicy = retryPolicy;
    this.clock = clock;
    this.deadLetters = deadLetters;
    this.audit = audit;
  }

  public Publication get(Long publicationId) {
    return state.get(publicationId);
  }

  public MultiPlatformPublicationService(
      ContentDraftRepository drafts,
      ContentDraftReadinessService readiness,
      PublicationStateService state,
      PublicationChannelAdapterRegistry adapters,
      ChannelContentFormatter formatter,
      PublicationRetryPolicy retryPolicy,
      Clock clock) {
    this(drafts, readiness, state, adapters, formatter, retryPolicy, clock, null, null);
  }

  public Publication publish(Long draftId, PublicationPlatform platform, String destination) {
    if (draftId == null
        || draftId <= 0
        || platform == null
        || destination == null
        || destination.isBlank()) {
      throw new IllegalArgumentException("Draft, platform and destination are required");
    }

    String normalizedDestination = destination.trim();
    String identity =
        platform == PublicationPlatform.TELEGRAM
            ? normalizedDestination
            : platform.name() + ":" + normalizedDestination;
    if (identity.length() > 160) {
      throw new IllegalArgumentException("Platform destination is too long");
    }

    ContentDraft draft =
        drafts.findById(draftId).orElseThrow(() -> new ContentDraftNotFoundException(draftId));
    if (draft.getStatus() != ContentDraftStatus.APPROVED) {
      throw new IllegalStateException("Only approved drafts can be published");
    }

    ContentDraftReadinessService.ReadinessResult readinessResult = readiness.evaluate(draft);
    if (!readinessResult.ready()) {
      throw new IllegalStateException(
          "Draft is not ready for publication: " + String.join(",", readinessResult.blockers()));
    }

    PublicationChannelAdapter adapter = adapters.require(platform);
    if (!adapter.isConfigured()) {
      throw new IllegalStateException(
          platform + " publication adapter is not configured or its API capability is gated");
    }

    // Validate/format before creating an attempt; local failures must not strand SENDING.
    PublicationContent source = new PublicationContent(draft.getTitle(), draft.getBody(), null);
    PublicationContent formatted =
        new PublicationContent(
            source.title(), source.body(), null, formatter.format(platform, source));

    PublicationStateService.BeginAttemptResult begin =
        state.beginAttempt(draft, identity, platform);
    if (!begin.shouldSend()) {
      return state.get(begin.publicationId());
    }

    Publication current = state.get(begin.publicationId());
    if (audit != null) audit.record(current, "ATTEMPT_STARTED", "PENDING", "SENDING", "SYSTEM", "Provider dispatch started");

    PublicationDeliveryResult delivery;
    try {
      delivery = adapter.publish(normalizedDestination, formatted);
      if (delivery == null) {
        delivery =
            new PublicationDeliveryResult(
                PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
                null,
                null,
                "EMPTY_PROVIDER_RESULT",
                "Provider adapter returned no result");
      }
    } catch (RuntimeException exception) {
      log.warn(
          "Publication provider outcome is unknown: publicationId={}, platform={}",
          begin.publicationId(),
          platform,
          exception);
      delivery =
          new PublicationDeliveryResult(
              PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
              null,
              null,
              "PROVIDER_TRANSPORT_UNKNOWN",
              "No definitive provider response was received");
    }

    state.completeExternalAttempt(
        begin.publicationId(), begin.attemptNumber(), platform, delivery);
    Publication completed = state.get(begin.publicationId());
    if (audit != null) audit.record(completed, "ATTEMPT_COMPLETED", "SENDING", completed.getStatus().name(), "SYSTEM", delivery.errorCode());

    if (delivery.outcome() == PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE) {
      int retryCycleAttempt = completed.getRetryCycleAttemptCount();
      PublicationRetryPolicy.Decision decision =
          retryPolicy.evaluate(retryCycleAttempt, delivery, Instant.now(clock));
      if (decision.retryAllowed()) {
        state.scheduleRetry(begin.publicationId(), begin.attemptNumber(), decision.retryAt());
        if (audit != null) audit.record(state.get(begin.publicationId()), "RETRY_SCHEDULED", "FAILED", "RETRY_WAIT", "SYSTEM", decision.reason());
      } else if (retryPolicy.isRetryLimitReached(retryCycleAttempt, delivery) && deadLetters != null) {
        deadLetters.moveToDeadLetter(begin.publicationId(), "Automatic retry limit reached: " + delivery.errorCode());
      }
    }
    return state.get(begin.publicationId());
  }

  public int publishDueRetries(int limit) {
    if (limit < 1 || limit > 100) {
      throw new IllegalArgumentException("limit must be between 1 and 100");
    }

    List<Publication> due = state.findDueRetries(Instant.now(clock), limit);
    int processed = 0;
    for (Publication publication : due) {
      try {
        PublicationPlatform platform =
            PublicationPlatform.valueOf(publication.getProviderPlatform());
        String identity = publication.getChannelId();
        String prefix = platform.name() + ":";
        String destination =
            platform == PublicationPlatform.TELEGRAM
                ? identity
                : identity.startsWith(prefix) ? identity.substring(prefix.length()) : identity;
        publish(publication.getDraft().getId(), platform, destination);
        processed++;
      } catch (RuntimeException exception) {
        log.error(
            "Scheduled publication retry failed for publicationId={}",
            publication.getId(),
            exception);
      }
    }
    return processed;
  }
}
