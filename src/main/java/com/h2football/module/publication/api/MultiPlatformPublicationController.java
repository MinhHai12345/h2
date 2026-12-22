package com.h2football.module.publication.api;

import com.h2football.module.publication.application.MultiPlatformPublicationService;
import com.h2football.module.publication.application.PublicationChannelAdapterRegistry;
import com.h2football.module.publication.application.PublicationPlatform;
import com.h2football.module.publication.application.PublicationIdempotencyService;
import com.h2football.module.publication.application.IdempotencyConflictException;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.beans.factory.annotation.Autowired;
import com.h2football.module.publication.domain.model.Publication;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;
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
@RequestMapping("/api/fb/publications/channels")
public class MultiPlatformPublicationController {
  private final MultiPlatformPublicationService publications;
  private final PublicationChannelAdapterRegistry adapters;
  private final PublicationIdempotencyService idempotency;

  public MultiPlatformPublicationController(
      MultiPlatformPublicationService publications,
      PublicationChannelAdapterRegistry adapters) {
    this(publications, adapters, null);
  }

  @Autowired
  public MultiPlatformPublicationController(
      MultiPlatformPublicationService publications,
      PublicationChannelAdapterRegistry adapters,
      PublicationIdempotencyService idempotency) {
    this.publications = publications;
    this.adapters = adapters;
    this.idempotency = idempotency;
  }

  @GetMapping("/capabilities")
  public Map<PublicationPlatform, Boolean> capabilities() {
    return adapters.capabilities();
  }

  @PostMapping("/{platform}/drafts/{draftId}")
  @ResponseStatus(HttpStatus.OK)
  public PublicationResponse publish(
      @PathVariable PublicationPlatform platform,
      @PathVariable @Positive Long draftId,
      @RequestHeader("Idempotency-Key") String idempotencyKey,
      @Valid @RequestBody PublishRequest request) {
    if (idempotency == null) {
      return PublicationResponse.from(publications.publish(draftId, platform, request.destination()));
    }
    PublicationIdempotencyService.Reservation reservation =
        idempotency.reserve(idempotencyKey, draftId, platform.name(), request.destination().trim());
    if (!reservation.owner()) {
      if (reservation.publicationId() == null) throw new IdempotencyConflictException();
      return PublicationResponse.from(publications.get(reservation.publicationId()));
    }
    try {
      Publication publication = publications.publish(draftId, platform, request.destination());
      idempotency.complete(idempotencyKey, publication.getId());
      return PublicationResponse.from(publication);
    } catch (RuntimeException exception) {
      idempotency.release(idempotencyKey);
      throw exception;
    }
  }

  public PublicationResponse publish(
      PublicationPlatform platform, Long draftId, PublishRequest request) {
    return PublicationResponse.from(
        publications.publish(draftId, platform, request.destination()));
  }

  public record PublishRequest(@NotBlank @Size(max = 160) String destination) {}

  public record PublicationResponse(
      Long publicationId,
      Long draftId,
      String destination,
      String status,
      int attempts,
      String providerPlatform,
      String providerPostId,
      Instant publishedAt,
      String lastErrorCode) {
    static PublicationResponse from(Publication publication) {
      return new PublicationResponse(
          publication.getId(),
          publication.getDraft().getId(),
          publication.getChannelId(),
          publication.getStatus().name(),
          publication.getAttemptCount(),
          publication.getProviderPlatform(),
          publication.getProviderPostId(),
          publication.getPublishedAt(),
          publication.getLastErrorCode());
    }
  }
}
