package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationPlatform;
import com.h2football.module.publication.application.PublicationReconciliationService;
import com.h2football.module.publication.domain.model.Publication;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/publications/{publicationId}/reconciliation")
public class PublicationReconciliationController {
  private final PublicationReconciliationService reconciliation;

  public PublicationReconciliationController(PublicationReconciliationService reconciliation) {
    this.reconciliation = reconciliation;
  }

  @PostMapping("/delivered")
  @ResponseStatus(HttpStatus.OK)
  public ReconciliationResponse confirmDelivered(
      @PathVariable @Positive Long publicationId, @Valid @RequestBody DeliveredRequest request) {
    return ReconciliationResponse.from(
        reconciliation.confirmDelivered(
            publicationId,
            request.platform(),
            request.externalPostId(),
            request.operator(),
            request.note()));
  }

  @PostMapping("/not-delivered")
  @ResponseStatus(HttpStatus.OK)
  public ReconciliationResponse confirmNotDelivered(
      @PathVariable Long publicationId, @Valid @RequestBody NotDeliveredRequest request) {
    return ReconciliationResponse.from(
        reconciliation.confirmNotDelivered(
            publicationId, request.operator(), request.reason()));
  }

  public record DeliveredRequest(
      @NotNull PublicationPlatform platform,
      @NotBlank @Size(max = 255) String externalPostId,
      @NotBlank @Size(max = 120) String operator,
      @NotBlank @Size(max = 1000) String note) {}

  public record NotDeliveredRequest(
      @NotBlank @Size(max = 120) String operator,
      @NotBlank @Size(max = 1000) String reason) {}

  public record ReconciliationResponse(
      Long publicationId,
      String status,
      String providerPlatform,
      String providerPostId,
      Instant publishedAt,
      String lastErrorCode) {
    static ReconciliationResponse from(Publication publication) {
      return new ReconciliationResponse(
          publication.getId(),
          publication.getStatus().name(),
          publication.getProviderPlatform(),
          publication.getProviderPostId(),
          publication.getPublishedAt(),
          publication.getLastErrorCode());
    }
  }
}
