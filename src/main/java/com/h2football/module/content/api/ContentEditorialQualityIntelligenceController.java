package com.h2football.module.content.api;

import com.h2football.module.content.application.ContentEditorialQualityIntelligenceService;
import com.h2football.module.content.application.ContentEditorialQualityIntelligenceService.QualityIntelligenceReport;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/content/drafts")
public class ContentEditorialQualityIntelligenceController {
  private final ContentEditorialQualityIntelligenceService intelligence;

  public ContentEditorialQualityIntelligenceController(
      ContentEditorialQualityIntelligenceService intelligence) {
    this.intelligence = intelligence;
  }

  @GetMapping("/{draftId}/editorial-quality")
  public QualityIntelligenceReport evaluate(@PathVariable Long draftId) {
    return intelligence.evaluate(draftId);
  }
}
