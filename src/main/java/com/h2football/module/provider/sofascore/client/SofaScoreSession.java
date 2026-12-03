package com.h2football.module.provider.sofascore.client;

/** A shared authenticated SofaScore browser session managed by SofaScoreSessionManager. */
public interface SofaScoreSession {

  SofaScoreApiResponse fetch(String endpoint);

  boolean isActive();

  record SofaScoreApiResponse(int status, String body) {}
}
