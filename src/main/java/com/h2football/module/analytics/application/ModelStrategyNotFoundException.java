package com.h2football.module.analytics.application;

public class ModelStrategyNotFoundException extends IllegalStateException {
  public ModelStrategyNotFoundException(String modelVersion) {
    super("No analytics strategy implementation is registered for model version: " + modelVersion);
  }
}
