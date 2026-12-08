package com.h2football.module.content.api;

import com.h2football.module.content.application.ContentPillarApplicationService;
import com.h2football.module.identity.domain.model.Provider;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/pillars")
public class ContentPillarController {
  private final ContentPillarApplicationService service;

  public ContentPillarController(ContentPillarApplicationService service) {
    this.service = service;
  }

  @GetMapping
  public List<ContentPillarApplicationService.ContentPillar> find(
      @RequestParam @Positive Long matchId,
      @RequestParam Provider provider) {
    return service.findPillars(matchId, provider);
  }
}
