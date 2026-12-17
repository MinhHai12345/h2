package com.h2football.module.provider.sofascore.client;

/** A shared authenticated SofaScore browser session managed by SofaScoreSessionManager. */
public interface SofaScoreSession {

  /** Navigates the shared Page to the data page before its API endpoints are requested. */
  void prepare(SofaScorePageSpec pageSpec);

  SofaScoreApiResponse fetch(String endpoint);

  boolean isActive();

  record SofaScoreApiResponse(int status, String body) {}
}
