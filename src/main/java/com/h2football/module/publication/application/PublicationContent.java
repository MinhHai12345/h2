package com.h2football.module.publication.application;

import java.net.URI;

public record PublicationContent(String title, String body, URI mediaUri, String formattedText) {
  public PublicationContent(String title, String body, URI mediaUri) {
    this(title, body, mediaUri, null);
  }

  public PublicationContent {
    if (title == null || title.isBlank()) throw new IllegalArgumentException("title is required");
    if (body == null || body.isBlank()) throw new IllegalArgumentException("body is required");
  }

  public String plainText() {
    return formattedText == null || formattedText.isBlank()
        ? title.trim() + "\n\n" + body.trim()
        : formattedText.trim();
  }
}
