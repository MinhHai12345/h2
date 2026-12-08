package com.h2football.module.content.api;

import com.h2football.module.content.application.ContentFormatApplicationService;
import com.h2football.module.content.application.ContentFormatApplicationService.ContentFormatVariant;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/drafts")
public class ContentFormatController {
  private final ContentFormatApplicationService service;

  public ContentFormatController(ContentFormatApplicationService service) {
    this.service = service;
  }

  @GetMapping("/{draftId}/formats")
  public List<ContentFormatVariant> generate(@PathVariable @Positive Long draftId) {
    return service.generate(draftId);
  }
}
