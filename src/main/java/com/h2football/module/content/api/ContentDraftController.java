package com.h2football.module.content.api;

import com.h2football.module.content.application.ContentDraftApplicationService;
import com.h2football.module.content.application.ContentDraftQualityService;
import com.h2football.module.content.application.ContentDraftReadinessService;
import com.h2football.module.content.domain.model.ContentDraft;
import com.h2football.module.content.domain.model.ContentDraftEvidence;
import com.h2football.module.content.domain.model.ContentDraftStatus;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/drafts")
public class ContentDraftController {
  private final ContentDraftApplicationService service;
  private final ContentDraftReadinessService readiness;
  private final ContentDraftQualityService quality;

  public ContentDraftController(
      ContentDraftApplicationService service,
      ContentDraftReadinessService readiness,
      ContentDraftQualityService quality) {
    this.service = service;
    this.readiness = readiness;
    this.quality = quality;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public ContentDraftResponse generate(
      @RequestParam @Positive Long matchId, @RequestParam Provider provider) {
    return ContentDraftResponse.from(service.generate(matchId, provider));
  }

  @GetMapping("/{draftId}")
  public ContentDraftResponse get(@PathVariable @Positive Long draftId) {
    return ContentDraftResponse.from(service.get(draftId));
  }

  @GetMapping
  public List<ContentDraftResponse> findByMatch(@RequestParam @Positive Long matchId) {
    return service.findByMatch(matchId).stream().map(ContentDraftResponse::from).toList();
  }

  @GetMapping("/review-queue")
  public List<EditorialQueueItem> reviewQueue(
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
    return service.findReviewQueue(limit).stream()
        .map(
            draft ->
                new EditorialQueueItem(
                    ContentDraftResponse.from(draft),
                    quality.evaluate(draft),
                    readiness.evaluate(draft)))
        .toList();
  }

  @PostMapping("/{draftId}/submit-review")
  public ContentDraftResponse submitForReview(@PathVariable @Positive Long draftId) {
    return ContentDraftResponse.from(service.submitForReview(draftId));
  }

  @PostMapping("/{draftId}/approve")
  public ContentDraftResponse approve(
      @PathVariable @Positive Long draftId, @Valid @RequestBody ReviewRequest request) {
    return ContentDraftResponse.from(service.approve(draftId, request.reviewer(), request.note()));
  }

  @PostMapping("/{draftId}/reject")
  public ContentDraftResponse reject(
      @PathVariable @Positive Long draftId, @Valid @RequestBody RejectRequest request) {
    return ContentDraftResponse.from(service.reject(draftId, request.reviewer(), request.reason()));
  }

  @GetMapping("/{draftId}/quality")
  public ContentDraftQualityService.QualityReport quality(@PathVariable @Positive Long draftId) {
    return quality.evaluate(service.get(draftId));
  }

  @GetMapping("/{draftId}/readiness")
  public ContentDraftReadinessService.ReadinessResult readiness(
      @PathVariable @Positive Long draftId) {
    return readiness.evaluate(service.get(draftId));
  }

  public record EditorialQueueItem(
      ContentDraftResponse draft,
      ContentDraftQualityService.QualityReport quality,
      ContentDraftReadinessService.ReadinessResult readiness) {}

  public record ReviewRequest(
      @NotBlank @Size(max = 120) String reviewer, @Size(max = 1000) String note) {}

  public record RejectRequest(
      @NotBlank @Size(max = 120) String reviewer, @NotBlank @Size(max = 1000) String reason) {}

  public record ContentDraftResponse(
      Long id,
      Long matchId,
      String league,
      String homeTeam,
      String awayTeam,
      Provider provider,
      ContentDraftStatus status,
      String title,
      String body,
      String modelVersion,
      String templateVersion,
      int revision,
      Long analyticsSnapshotId,
      Instant analyticsComputedAt,
      Long strategyProfileVersion,
      String strategyGuidance,
      Instant createdAt,
      String reviewedBy,
      Instant reviewedAt,
      String reviewNote,
      List<EvidenceResponse> evidence) {
    static ContentDraftResponse from(ContentDraft draft) {
      var match = draft.getMatch();
      return new ContentDraftResponse(
          draft.getId(),
          match.getId(),
          match.getSeason().getLeague().getName(),
          match.getHomeTeam().getName(),
          match.getAwayTeam().getName(),
          draft.getProvider(),
          draft.getStatus(),
          draft.getTitle(),
          draft.getBody(),
          draft.getModelVersion(),
          draft.getTemplateVersion(),
          draft.getRevision(),
          draft.getAnalytics().getId(),
          draft.getAnalyticsComputedAt(),
          draft.getStrategyProfileVersion(),
          draft.getStrategyGuidance(),
          draft.getCreatedAt(),
          draft.getReviewedBy(),
          draft.getReviewedAt(),
          draft.getReviewNote(),
          draft.getEvidence().stream().map(EvidenceResponse::from).toList());
    }
  }

  public record EvidenceResponse(
      Long id,
      String claimKey,
      String claimLabel,
      String sourceType,
      Long sourceRecordId,
      String sourceField,
      String sourceValue) {
    static EvidenceResponse from(ContentDraftEvidence item) {
      return new EvidenceResponse(
          item.getId(),
          item.getClaimKey(),
          item.getClaimLabel(),
          item.getSourceType(),
          item.getSourceRecordId(),
          item.getSourceField(),
          item.getSourceValue());
    }
  }
}
