package com.h2football.module.publication.application;

public record PublicationDeliveryResult(
    Outcome outcome,
    String externalPostId,
    Integer httpStatus,
    String errorCode,
    String responseSummary,
    Long retryAfterSeconds) {
  public enum Outcome {
    DELIVERED,
    DEFINITIVE_FAILURE,
    DELIVERY_UNKNOWN,
    UNSUPPORTED
  }

  public PublicationDeliveryResult(
      Outcome outcome,
      String externalPostId,
      Integer httpStatus,
      String errorCode,
      String responseSummary) {
    this(outcome, externalPostId, httpStatus, errorCode, responseSummary, null);
  }

  public PublicationDeliveryResult {
    if (outcome == null) {
      throw new IllegalArgumentException("outcome is required");
    }
    if (outcome == Outcome.DELIVERED
        && (externalPostId == null || externalPostId.isBlank())) {
      throw new IllegalArgumentException("A delivered publication requires an external post id");
    }
    if (externalPostId != null && externalPostId.length() > 255) {
      throw new IllegalArgumentException("externalPostId must not exceed 255 characters");
    }
    if (httpStatus != null && (httpStatus < 100 || httpStatus > 599)) {
      throw new IllegalArgumentException("httpStatus must be a valid HTTP status");
    }
    if (retryAfterSeconds != null && retryAfterSeconds < 0) {
      throw new IllegalArgumentException("retryAfterSeconds must not be negative");
    }
    errorCode = truncate(errorCode, 80);
    responseSummary = truncate(responseSummary, 500);
  }

  public boolean delivered() {
    return outcome == Outcome.DELIVERED;
  }

  private static String truncate(String value, int maxLength) {
    if (value == null) {
      return null;
    }
    String normalized = value.trim();
    return normalized.length() <= maxLength
        ? normalized
        : normalized.substring(0, maxLength);
  }
}
