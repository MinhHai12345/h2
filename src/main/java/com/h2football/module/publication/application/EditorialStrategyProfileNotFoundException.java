package com.h2football.module.publication.application;

public class EditorialStrategyProfileNotFoundException extends RuntimeException {
  public EditorialStrategyProfileNotFoundException(Long profileId) {
    super("Editorial strategy profile not found: " + profileId);
  }

  public EditorialStrategyProfileNotFoundException(String message) {
    super(message);
  }
}
