package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationOperationsService;
import com.h2football.module.publication.domain.model.Publication;
import com.h2football.module.publication.domain.model.PublicationStatus;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/publications/operations")
public class PublicationOperationsController {
  private static final int MAX_PAGE_SIZE = 100;

  private final PublicationOperationsService operations;

  public PublicationOperationsController(PublicationOperationsService operations) {
    this.operations = operations;
  }

  @GetMapping("/dashboard")
  public PublicationDashboardResponse dashboard() {
    PublicationOperationsService.Dashboard dashboard = operations.dashboard();
    return new PublicationDashboardResponse(
        dashboard.summary(),
        new AttentionQueueResponse(
            dashboard.attention().staleSendingThresholdMinutes(),
            dashboard.attention().staleSending().stream()
                .map(PublicationItemResponse::from)
                .toList(),
            dashboard.attention().deliveryUnknown().stream()
                .map(PublicationItemResponse::from)
                .toList()),
        dashboard.events().stream().map(PublicationCalendarItemResponse::from).toList(),
        dashboard.dailyActivity(),
        dashboard.windowStart(),
        dashboard.windowEnd());
  }

  @GetMapping("/summary")
  @ResponseStatus(HttpStatus.OK)
  public PublicationOperationsService.Summary summary() {
    return operations.summary();
  }

  @GetMapping
  public PublicationPageResponse findAll(
      @RequestParam(required = false) PublicationStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    if (page < 0) {
      throw new IllegalArgumentException("page must not be negative");
    }
    if (size < 1 || size > MAX_PAGE_SIZE) {
      throw new IllegalArgumentException("size must be between 1 and 100");
    }
    Page<Publication> result = operations.findAll(status, PageRequest.of(page, size));
    return PublicationPageResponse.from(result);
  }

  @GetMapping("/calendar")
  public PublicationCalendarResponse calendar(
      @RequestParam Instant from, @RequestParam Instant to) {
    List<PublicationCalendarItemResponse> events =
        operations.findCalendarEvents(from, to).stream()
            .map(PublicationCalendarItemResponse::from)
            .toList();
    return new PublicationCalendarResponse(from, to, events);
  }

  @GetMapping("/attention")
  public AttentionQueueResponse attentionQueue() {
    PublicationOperationsService.AttentionQueue queue = operations.attentionQueue();
    return new AttentionQueueResponse(
        queue.staleSendingThresholdMinutes(),
        queue.staleSending().stream().map(PublicationItemResponse::from).toList(),
        queue.deliveryUnknown().stream().map(PublicationItemResponse::from).toList());
  }

  public record PublicationDashboardResponse(
      PublicationOperationsService.Summary summary,
      AttentionQueueResponse attention,
      List<PublicationCalendarItemResponse> upcomingEvents,
      List<PublicationOperationsService.DailyActivity> dailyActivity,
      Instant windowStart,
      Instant windowEnd) {}

  public record PublicationPageResponse(
      List<PublicationItemResponse> items, int page, int size, long totalElements, int totalPages) {
    static PublicationPageResponse from(Page<Publication> page) {
      return new PublicationPageResponse(
          page.getContent().stream().map(PublicationItemResponse::from).toList(),
          page.getNumber(),
          page.getSize(),
          page.getTotalElements(),
          page.getTotalPages());
    }
  }

  public record PublicationItemResponse(
      Long publicationId,
      Long draftId,
      String channelId,
      PublicationStatus status,
      int attemptCount,
      String providerPlatform,
      String providerPostId,
      Long telegramMessageId,
      Instant updatedAt,
      Instant publishedAt,
      Instant nextRetryAt,
      String lastErrorCode) {
    static PublicationItemResponse from(Publication publication) {
      return new PublicationItemResponse(
          publication.getId(),
          publication.getDraft().getId(),
          publication.getChannelId(),
          publication.getStatus(),
          publication.getAttemptCount(),
          publication.getProviderPlatform(),
          publication.getProviderPostId(),
          publication.getTelegramMessageId(),
          publication.getUpdatedAt(),
          publication.getPublishedAt(),
          publication.getNextRetryAt(),
          publication.getLastErrorCode());
    }
  }

  public record PublicationCalendarResponse(
      Instant from, Instant to, List<PublicationCalendarItemResponse> events) {}

  public record PublicationCalendarItemResponse(
      Long publicationId,
      Long draftId,
      String channelId,
      PublicationStatus status,
      Instant eventAt,
      Instant scheduledAt,
      Instant publishedAt,
      int attemptCount) {
    static PublicationCalendarItemResponse from(Publication publication) {
      Instant eventAt =
          publication.getStatus() == PublicationStatus.PUBLISHED
              ? publication.getPublishedAt()
              : publication.getScheduledAt();
      return new PublicationCalendarItemResponse(
          publication.getId(),
          publication.getDraft().getId(),
          publication.getChannelId(),
          publication.getStatus(),
          eventAt,
          publication.getScheduledAt(),
          publication.getPublishedAt(),
          publication.getAttemptCount());
    }
  }

  public record AttentionQueueResponse(
      long staleSendingThresholdMinutes,
      List<PublicationItemResponse> staleSending,
      List<PublicationItemResponse> deliveryUnknown) {}
}
