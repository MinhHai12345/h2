package com.h2football.module.publication.api;

import com.h2football.module.publication.application.PublicationPerformanceService;
import com.h2football.module.publication.domain.model.PublicationPerformanceSnapshot;
import com.h2football.module.publication.domain.model.PublicationPerformanceSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/publications")
public class PublicationPerformanceController {
  private final PublicationPerformanceService service;

  public PublicationPerformanceController(PublicationPerformanceService service) {
    this.service = service;
  }

  @PostMapping("/{publicationId}/performance-snapshots")
  @ResponseStatus(HttpStatus.CREATED)
  public SnapshotResponse record(
      @PathVariable Long publicationId, @Valid @RequestBody RecordSnapshotRequest request) {
    return SnapshotResponse.from(
        service.record(
            publicationId,
            request.observedAt(),
            request.views(),
            request.reactions(),
            request.forwards(),
            request.comments(),
            request.source()));
  }

  @GetMapping("/performance/summary")
  public PublicationPerformanceService.PerformanceReport report(
      @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
    return service.report(from, to);
  }

  public record RecordSnapshotRequest(
      @NotNull Instant observedAt,
      @PositiveOrZero long views,
      @PositiveOrZero long reactions,
      @PositiveOrZero long forwards,
      @PositiveOrZero long comments,
      @NotNull PublicationPerformanceSource source) {}

  public record SnapshotResponse(
      Long id,
      Long publicationId,
      Instant observedAt,
      long views,
      long reactions,
      long forwards,
      long comments,
      PublicationPerformanceSource source) {
    static SnapshotResponse from(PublicationPerformanceSnapshot snapshot) {
      return new SnapshotResponse(
          snapshot.getId(),
          snapshot.getPublication().getId(),
          snapshot.getObservedAt(),
          snapshot.getViews(),
          snapshot.getReactions(),
          snapshot.getForwards(),
          snapshot.getComments(),
          snapshot.getSource());
    }
  }
}
