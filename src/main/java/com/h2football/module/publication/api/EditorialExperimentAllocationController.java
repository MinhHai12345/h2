package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialExperimentAllocationService;
import com.h2football.module.publication.application.EditorialExperimentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
@RequestMapping("/api/fb/content/experiments")
public class EditorialExperimentAllocationController {
  private final EditorialExperimentAllocationService allocation;

  public EditorialExperimentAllocationController(
      EditorialExperimentAllocationService allocation) {
    this.allocation = allocation;
  }

  @PostMapping("/{experimentId}/assignments/allocate")
  @ResponseStatus(HttpStatus.CREATED)
  public EditorialExperimentService.AssignmentResponse allocate(
      @PathVariable @Positive Long experimentId,
      @Valid @RequestBody AllocateDraftRequest request) {
    return allocation.allocate(
        experimentId, new EditorialExperimentService.AllocateDraftRequest(request.draftId()));
  }

  public record AllocateDraftRequest(@NotNull @Positive Long draftId) {}
}
