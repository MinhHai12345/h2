package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialStrategyProfileService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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
@RequestMapping("/api/fb/content/strategy-profiles")
public class EditorialStrategyProfileController {
  private final EditorialStrategyProfileService profiles;

  public EditorialStrategyProfileController(EditorialStrategyProfileService profiles) {
    this.profiles = profiles;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  public EditorialStrategyProfileService.ProfileResponse create(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return profiles.create(from, to);
  }

  @PostMapping("/{profileId}/activate")
  public EditorialStrategyProfileService.ProfileResponse activate(
      @PathVariable Long profileId, @Valid @RequestBody ActivationRequest request) {
    return profiles.activate(profileId, request.reviewer());
  }

  @GetMapping("/active")
  public EditorialStrategyProfileService.ProfileResponse active() {
    return profiles.getActive();
  }

  @GetMapping("/{profileId}")
  public EditorialStrategyProfileService.ProfileResponse get(@PathVariable Long profileId) {
    return profiles.get(profileId);
  }

  public record ActivationRequest(
      @NotBlank @Size(max = 120) String reviewer) {}
}
