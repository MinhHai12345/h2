package com.h2football.module.publication.application;

public record PublicationDeliveryResult(
    Outcome outcome,
    String externalPostId,
    Integer httpStatus,
    String errorCode,
    String responseSummary) {
  public enum Outcome { DELIVERED, DEFINITIVE_FAILURE, DELIVERY_UNKNOWN, UNSUPPORTED }

  public PublicationDeliveryResult {
    if (outcome == null) throw new IllegalArgumentException("outcome is required");
    if (outcome == Outcome.DELIVERED && (externalPostId == null || externalPostId.isBlank())) {
      throw new IllegalArgumentException("A delivered publication requires an external post id");
    }
  }

  public boolean delivered() { return outcome == Outcome.DELIVERED; }
}
