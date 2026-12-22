package com.h2football.module.content.application;

import java.util.List;

/** Provider boundary for evidence-grounded editorial text generation. */
public interface ContentGenerationProvider {
  GeneratedContent generate(GenerationRequest request);

  record GenerationRequest(
      String language,
      String contentType,
      String matchContext,
      String baselineTitle,
      String baselineBody,
      List<EvidenceItem> evidence) {}

  record EvidenceItem(String key, String label, String value, String sourceField) {}

  record GeneratedContent(
      String title,
      String body,
      String provider,
      String model,
      Integer promptTokens,
      Integer completionTokens) {
    public GeneratedContent(String title, String body, String provider, String model) {
      this(title, body, provider, model, null, null);
    }
  }
}
