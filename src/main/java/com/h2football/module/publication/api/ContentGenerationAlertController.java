package com.h2football.module.publication.api;

import com.h2football.module.publication.application.ContentGenerationAlertService;
import com.h2football.module.publication.application.ContentGenerationAlertService.EvaluationResult;
import com.h2football.module.publication.domain.model.ContentGenerationAlert;
import com.h2football.module.publication.domain.model.ContentGenerationAlertStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Validated
@RequestMapping("/api/fb/content/generation/alerts")
public class ContentGenerationAlertController {
  private final ContentGenerationAlertService alerts;

  public ContentGenerationAlertController(ContentGenerationAlertService alerts) {
    this.alerts = alerts;
  }

  @PostMapping("/evaluate")
  public EvaluationResult evaluate(
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant from,
      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          Instant to) {
    return alerts.evaluate(from, to);
  }

  @GetMapping
  public List<ContentGenerationAlert> list(
      @RequestParam(required = false) ContentGenerationAlertStatus status,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size) {
    return alerts.list(status, page, size);
  }

  @PostMapping("/{id}/acknowledge")
  public ContentGenerationAlert acknowledge(
      @PathVariable Long id, @RequestHeader("X-Operator") String operator) {
    return alerts.acknowledge(id, operator);
  }

  @PostMapping("/{id}/resolve")
  public ContentGenerationAlert resolve(
      @PathVariable Long id, @RequestHeader("X-Operator") String operator) {
    return alerts.resolve(id, operator);
  }
}
