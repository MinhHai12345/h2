package com.h2football.module.publication.application;

import com.h2football.module.content.application.ContentDraftNotFoundException;
import com.h2football.module.content.application.ContentDraftReadinessService;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.content.domain.repository.ContentDraftRepository;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAttempt;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class PublicationApplicationService {
  private static final Logger log = LoggerFactory.getLogger(PublicationApplicationService.class);

  private final ContentDraftRepository drafts;
  private final ContentDraftReadinessService readiness;
  private final PublicationStateService state;
  private final TelegramPublisher telegram;
  private final String channelId;

  public PublicationApplicationService(
      ContentDraftRepository drafts,
      ContentDraftReadinessService readiness,
      PublicationStateService state,
      TelegramPublisher telegram,
      @Value("$" + "{app.social.telegram.channel-id:}") String channelId) {
    this.drafts = drafts;
    this.readiness = readiness;
    this.state = state;
    this.telegram = telegram;
    this.channelId = channelId;
  }

  public Publication publish(Long draftId) {
    if (draftId == null || draftId <= 0) {
      throw new IllegalArgumentException("Positive draftId is required");
    }
    if (channelId == null || channelId.isBlank()) {
      throw new IllegalStateException("Telegram channel is not configured");
    }

    ContentDraft draft =
        drafts.findById(draftId).orElseThrow(() -> new ContentDraftNotFoundException(draftId));
    if (draft.getStatus() != ContentDraftStatus.APPROVED) {
      throw new IllegalStateException("Only approved drafts can be published");
    }
    ContentDraftReadinessService.ReadinessResult result = readiness.evaluate(draft);
    if (!result.ready()) {
      throw new IllegalStateException(
          "Draft is not ready for publication: " + String.join(",", result.blockers()));
    }

    PublicationStateService.BeginAttemptResult begin = state.beginAttempt(draft, channelId);
    if (!begin.shouldSend()) {
      return state.get(begin.publicationId());
    }

    TelegramPublishResult sendResult;
    try {
      sendResult = telegram.publish(draft.getTitle() + "\n\n" + draft.getBody());
      if (sendResult == null) {
        sendResult =
            new TelegramPublishResult(
                false,
                false,
                null,
                null,
                "EMPTY_TELEGRAM_RESULT",
                "Telegram adapter returned no result");
      }
    } catch (RuntimeException exception) {
      log.warn("Telegram delivery outcome is unknown for publicationId={}", begin.publicationId());
      sendResult =
          new TelegramPublishResult(
              false,
              false,
              null,
              null,
              "TRANSPORT_OUTCOME_UNKNOWN",
              "No definitive response was received; manual reconciliation is required");
    }

    state.completeAttempt(begin.publicationId(), begin.attemptNumber(), sendResult);
    return state.get(begin.publicationId());
  }

  public Publication schedule(Long draftId, Instant scheduledAt) {
    if (draftId == null || draftId <= 0) {
      throw new IllegalArgumentException("Positive draftId is required");
    }
    if (channelId == null || channelId.isBlank()) {
      throw new IllegalStateException("Telegram channel is not configured");
    }
    ContentDraft draft =
        drafts.findById(draftId).orElseThrow(() -> new ContentDraftNotFoundException(draftId));
    if (draft.getStatus() != ContentDraftStatus.APPROVED) {
      throw new IllegalStateException("Only approved drafts can be scheduled");
    }
    ContentDraftReadinessService.ReadinessResult result = readiness.evaluate(draft);
    if (!result.ready()) {
      throw new IllegalStateException(
          "Draft is not ready for publication: " + String.join(",", result.blockers()));
    }
    return state.schedule(draft, channelId, scheduledAt);
  }

  public int publishDueScheduled(int limit) {
    if (limit < 1 || limit > 100) {
      throw new IllegalArgumentException("limit must be between 1 and 100");
    }
    List<Publication> due = state.findDueScheduled(Instant.now(), limit);
    int completed = 0;
    for (Publication publication : due) {
      try {
        publish(publication.getDraft().getId());
        completed++;
      } catch (RuntimeException exception) {
        log.error(
            "Scheduled publication failed for publicationId={}", publication.getId(), exception);
      }
    }
    return completed;
  }

  public Publication cancelSchedule(Long publicationId) {
    return state.cancelSchedule(publicationId);
  }

  public Publication reconcilePublished(
      Long publicationId, Long messageId, String operator, String note) {
    return state.reconcilePublished(publicationId, messageId, operator, note);
  }

  public Publication reconcileNotDelivered(Long publicationId, String operator, String reason) {
    return state.reconcileNotDelivered(publicationId, operator, reason);
  }

  public Publication get(Long publicationId) {
    if (publicationId == null || publicationId <= 0) {
      throw new IllegalArgumentException("Positive publicationId is required");
    }
    return state.get(publicationId);
  }

  public List<PublicationAttempt> getAttempts(Long publicationId) {
    if (publicationId == null || publicationId <= 0) {
      throw new IllegalArgumentException("Positive publicationId is required");
    }
    return state.getAttempts(publicationId);
  }
}
