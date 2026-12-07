package com.h2football.module.publication.application;

public class PublicationNotFoundException extends RuntimeException {
  public PublicationNotFoundException(Long publicationId) {
    super("Publication not found: " + publicationId);
  }
}
