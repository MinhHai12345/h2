package com.h2football.module.publication.api;

import com.h2football.module.publication.application.ContentPerformanceFeedbackService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/performance")
public class ContentPerformanceFeedbackController {
  private final ContentPerformanceFeedbackService feedback;

  public ContentPerformanceFeedbackController(ContentPerformanceFeedbackService feedback) {
    this.feedback = feedback;
  }

  @GetMapping("/feedback-brief")
  public ContentPerformanceFeedbackService.FeedbackBrief generate(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return feedback.generate(from, to);
  }
}
