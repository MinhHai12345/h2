package com.h2football.module.content.application;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ContentEvidenceValidator {
  private static final Pattern NUMBER = Pattern.compile("(?<![\\p{L}])\\d+(?:[.,]\\d+)?%?");

  public ValidationResult validate(
      String title,
      String body,
      String baselineTitle,
      String baselineBody,
      java.util.List<ContentGenerationProvider.EvidenceItem> evidence) {
    java.util.List<String> errors = new java.util.ArrayList<>();
    if (title == null || title.isBlank() || title.length() > 200)
      errors.add("TITLE_SCHEMA_INVALID");
    if (body == null || body.isBlank() || body.length() > 8000) errors.add("BODY_SCHEMA_INVALID");
    if (baselineTitle == null || baselineBody == null || evidence == null || evidence.isEmpty()) {
      errors.add("SOURCE_EVIDENCE_MISSING");
    } else if (title != null && body != null) {
      Set<String> allowed = numbers(baselineTitle + "\n" + baselineBody);
      Set<String> actual = numbers(title + "\n" + body);
      if (!allowed.containsAll(actual)) errors.add("UNSUPPORTED_NUMERIC_CLAIM");
      for (ContentGenerationProvider.EvidenceItem item : evidence) {
        if (item == null
            || item.value() == null
            || item.value().isBlank()
            || !body.contains(item.value())) errors.add("EVIDENCE_VALUE_MISSING");
      }
    }
    return new ValidationResult(errors.isEmpty(), java.util.List.copyOf(errors));
  }

  private Set<String> numbers(String value) {
    Set<String> result = new HashSet<>();
    Matcher matcher = NUMBER.matcher(value);
    while (matcher.find()) result.add(matcher.group());
    return result;
  }

  public record ValidationResult(boolean valid, java.util.List<String> errors) {}
}
