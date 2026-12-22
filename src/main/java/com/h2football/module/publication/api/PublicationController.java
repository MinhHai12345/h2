package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationApplicationService;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationAttempt;
import com.h2football.module.publication.domain.model.PublicationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/publications")
public class PublicationController {
  private final PublicationApplicationService service;

  public PublicationController(PublicationApplicationService service) {
    this.service = service;
  }

  @PostMapping("/drafts/{draftId}/telegram")
  @ResponseStatus(HttpStatus.OK)
  public PublicationResponse publish(@PathVariable @Positive Long draftId) {
    return PublicationResponse.from(service.publish(draftId));
  }

  @PostMapping("/drafts/{draftId}/telegram/schedule")
  @ResponseStatus(HttpStatus.CREATED)
  public PublicationResponse schedule(
      @PathVariable @Positive Long draftId, @Valid @RequestBody ScheduleRequest request) {
    return PublicationResponse.from(service.schedule(draftId, request.scheduledAt()));
  }

  @PostMapping("/{publicationId}/cancel-schedule")
  public PublicationResponse cancelSchedule(@PathVariable @Positive Long publicationId) {
    return PublicationResponse.from(service.cancelSchedule(publicationId));
  }

  @GetMapping("/{publicationId}")
  public PublicationResponse get(@PathVariable @Positive Long publicationId) {
    return PublicationResponse.from(service.get(publicationId));
  }

  @GetMapping("/{publicationId}/attempts")
  public List<AttemptResponse> attempts(@PathVariable @Positive Long publicationId) {
    return service.getAttempts(publicationId).stream().map(AttemptResponse::from).toList();
  }

  @PostMapping("/{publicationId}/reconcile/published")
  public PublicationResponse reconcilePublished(
      @PathVariable @Positive Long publicationId,
      @Valid @RequestBody PublishedReconciliation request) {
    return PublicationResponse.from(
        service.reconcilePublished(
            publicationId, request.telegramMessageId(), request.operator(), request.note()));
  }

  @PostMapping("/{publicationId}/reconcile/not-delivered")
  public PublicationResponse reconcileNotDelivered(
      @PathVariable @Positive Long publicationId,
      @Valid @RequestBody FailedReconciliation request) {
    return PublicationResponse.from(
        service.reconcileNotDelivered(publicationId, request.operator(), request.reason()));
  }

  public record ScheduleRequest(@NotNull @Future Instant scheduledAt) {}

  public record PublishedReconciliation(
      @NotNull @Positive Long telegramMessageId,
      @NotBlank @Size(max = 120) String operator,
      @NotBlank @Size(max = 1000) String note) {}

  public record FailedReconciliation(
      @NotBlank @Size(max = 120) String operator, @NotBlank @Size(max = 1000) String reason) {}

  public record PublicationResponse(
      Long id,
      Long draftId,
      String channelId,
      PublicationStatus status,
      Instant scheduledAt,
      int attemptCount,
      Long telegramMessageId,
      Instant publishedAt,
      String lastErrorCode,
      String reconciledBy,
      Instant reconciledAt,
      String reconciliationNote) {
    static PublicationResponse from(Publication publication) {
      return new PublicationResponse(
          publication.getId(),
          publication.getDraft().getId(),
          publication.getChannelId(),
          publication.getStatus(),
          publication.getScheduledAt(),
          publication.getAttemptCount(),
          publication.getTelegramMessageId(),
          publication.getPublishedAt(),
          publication.getLastErrorCode(),
          publication.getReconciledBy(),
          publication.getReconciledAt(),
          publication.getReconciliationNote());
    }
  }

  public record AttemptResponse(
      Long id,
      int attemptNumber,
      String status,
      Instant requestedAt,
      Instant completedAt,
      Integer httpStatus,
      Long telegramMessageId,
      String errorCode,
      String responseSummary) {
    static AttemptResponse from(PublicationAttempt attempt) {
      return new AttemptResponse(
          attempt.getId(),
          attempt.getAttemptNumber(),
          attempt.getStatus().name(),
          attempt.getRequestedAt(),
          attempt.getCompletedAt(),
          attempt.getHttpStatus(),
          attempt.getTelegramMessageId(),
          attempt.getErrorCode(),
          attempt.getResponseSummary());
    }
  }
}
