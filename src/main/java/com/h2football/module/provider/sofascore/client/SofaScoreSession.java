package com.h2football.module.provider.sofascore.client;

/**
 * A reusable authenticated SofaScore browser session.
 *
 * <p>The session owns one page. Closing it releases that page while the persistent browser
 * context remains managed by {@link SofaScoreBrowserSessionManager}.
 */
public interface SofaScoreSession extends AutoCloseable {

  SofaScoreApiResponse fetch(String endpoint);

  boolean isActive();

  @Override
  void close();

  record SofaScoreApiResponse(int status, String body) {}
}
