package com.h2football.module.content.api;

import com.h2football.module.content.application.EditorialOpportunityApplicationService;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/opportunities")
public class EditorialOpportunityController {
  private final EditorialOpportunityApplicationService service;

  public EditorialOpportunityController(EditorialOpportunityApplicationService service) {
    this.service = service;
  }

  @GetMapping
  public List<EditorialOpportunityApplicationService.EditorialOpportunity> find(
      @RequestParam Provider provider,
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to,
      @RequestParam(required = false) @Min(1) @Max(100) Integer limit) {
    return service.findOpportunities(provider, from, to, limit);
  }
}
