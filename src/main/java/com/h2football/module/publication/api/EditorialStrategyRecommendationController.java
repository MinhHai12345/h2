package com.h2football.module.publication.api;

import com.h2football.module.publication.application.EditorialStrategyRecommendationService;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/fb/publications/performance")
public class EditorialStrategyRecommendationController {
  private final EditorialStrategyRecommendationService recommendations;

  public EditorialStrategyRecommendationController(
      EditorialStrategyRecommendationService recommendations) {
    this.recommendations = recommendations;
  }

  @GetMapping("/editorial-strategy")
  public EditorialStrategyRecommendationService.StrategyReport recommend(
      @RequestParam(required = false) Instant from,
      @RequestParam(required = false) Instant to) {
    return recommendations.recommend(from, to);
  }
}
