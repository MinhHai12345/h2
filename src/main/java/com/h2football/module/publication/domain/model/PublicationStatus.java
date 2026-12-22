package com.h2football.module.publication.domain.model;

public enum PublicationStatus {
  PENDING,
  SCHEDULED,
  SENDING,
  RETRY_WAIT,
  PUBLISHED,
  FAILED,
  CANCELLED,
  DELIVERY_UNKNOWN
}
