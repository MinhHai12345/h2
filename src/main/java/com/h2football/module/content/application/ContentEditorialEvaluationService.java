package com.h2football.module.content.application;

import org.springframework.stereotype.Service;

@Service
public class ContentEditorialEvaluationService {
  public Evaluation evaluate(String title, String body,
      ContentEvidenceValidator.ValidationResult validation) {
    if (title == null || body == null || validation == null) {
      throw new IllegalArgumentException("Content and validation result are required");
    }
    int score = 100;
    if (title.length() < 20 || title.length() > 120) score -= 10;
    if (body.length() < 250) score -= 15;
    if (body.length() > 3500) score -= 10;
    if (body.lines().filter(String::isBlank).count() > 12) score -= 5;
    if (!validation.valid()) score -= 50;
    int paragraphs = (int) body.lines().filter(line -> !line.isBlank()).count();
    if (paragraphs < 3) score -= 5;
    return new Evaluation(Math.max(0, score), score >= 75,
        java.util.List.of("FACTUAL_GROUNDING", "READABILITY", "SOCIAL_LENGTH"));
  }

  public record Evaluation(int score, boolean publishableForReview, java.util.List<String> dimensions) {}
}
