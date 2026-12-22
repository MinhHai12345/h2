package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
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
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentController {
  private final EditorialExperimentService experiments;

  public EditorialExperimentController(EditorialExperimentService experiments) {
    this.experiments = experiments;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public EditorialExperimentService.ExperimentResponse create(
      @Valid @RequestBody CreateExperimentRequest request) {
    return experiments.create(
        new EditorialExperimentService.CreateExperimentRequest(
            request.title(),
            request.hypothesis(),
            request.channelId(),
            request.minimumSampleSize(),
            request.variants().stream()
                .map(
                    variant ->
                        new EditorialExperimentService.VariantRequest(
                            variant.variantKey(), variant.name(), variant.description()))
                .toList()));
  }

  @PostMapping("/{experimentId}/start")
  public EditorialExperimentService.ExperimentResponse start(@PathVariable Long experimentId) {
    return experiments.start(experimentId);
  }

  @PostMapping("/{experimentId}/assignments")
  @ResponseStatus(HttpStatus.CREATED)
  public EditorialExperimentService.AssignmentResponse assign(
      @PathVariable Long experimentId, @Valid @RequestBody AssignDraftRequest request) {
    return experiments.assign(
        experimentId,
        new EditorialExperimentService.AssignDraftRequest(request.draftId(), request.variantKey()));
  }

  @PostMapping("/{experimentId}/complete")
  public EditorialExperimentService.ExperimentResponse complete(@PathVariable Long experimentId) {
    return experiments.complete(experimentId);
  }

  @GetMapping("/{experimentId}")
  public EditorialExperimentService.ExperimentResponse get(@PathVariable Long experimentId) {
    return experiments.get(experimentId);
  }

  @GetMapping
  public List<EditorialExperimentService.ExperimentResponse> list() {
    return experiments.list();
  }

  public record CreateExperimentRequest(
      @NotBlank @Size(max = 160) String title,
      @NotBlank @Size(max = 2000) String hypothesis,
      @NotBlank @Size(max = 160) String channelId,
      @Min(2) @Max(10000) int minimumSampleSize,
      @NotNull @Size(min = 2, max = 5) List<@Valid VariantRequest> variants) {}

  public record VariantRequest(
      @NotBlank @Size(max = 40) String variantKey,
      @NotBlank @Size(max = 120) String name,
      @Size(max = 1000) String description) {}

  public record AssignDraftRequest(
      @NotNull @Positive Long draftId, @NotBlank @Size(max = 40) String variantKey) {}
}
