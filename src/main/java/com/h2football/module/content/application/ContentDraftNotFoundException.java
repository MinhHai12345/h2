package com.h2football.module.content.application;

public class ContentDraftNotFoundException extends RuntimeException {
  public ContentDraftNotFoundException(Long draftId) {
    super("Content draft not found: " + draftId);
  }
}
