package com.h2football.module.provider.sofascore.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.h2football.module.provider.sofascore.SofaScoreProperties;
import com.h2football.module.provider.sofascore.client.SofaScoreSession.SofaScoreApiResponse;
import com.microsoft.playwright.Page;
import org.springframework.stereotype.Component;

/** Opens reusable browser sessions and provides typed JSON deserialization. */
@Component
public class SofaScoreApiClient {
  private final SofaScoreBrowserSessionManager sessions;
  private final SofaScoreProperties properties;
  private final ObjectMapper objectMapper;

  public SofaScoreApiClient(
      SofaScoreBrowserSessionManager sessions,
      SofaScoreProperties properties,
      ObjectMapper objectMapper) {
    this.sessions = sessions;
    this.properties = properties;
    this.objectMapper = objectMapper;
  }

  /**
   * Opens one page on the default football route. All subsequent endpoint requests can reuse it
   * without navigating to endpoint-specific pages.
   */
  public SofaScoreSession openSession() {
    SofaScoreSession session = sessions.openSession();
    try {
      String homePage = properties.getWebUrl().replaceAll("/+$", "") + "/football";
      Page page = sessionPage(session);
      page.navigate(
          homePage,
          new Page.NavigateOptions()
              .setWaitUntil(com.microsoft.playwright.options.WaitUntilState.DOMCONTENTLOADED)
              .setTimeout(properties.getNavigationTimeoutMillis()));
      return session;
    } catch (Exception exception) {
      session.close();
      if (exception instanceof SofaScoreFetchException fetchException) {
        throw fetchException;
      }
      throw new SofaScoreFetchException("Failed to initialize SofaScore API session", exception);
    }
  }

  public <T> T fetch(SofaScoreSession session, String endpoint, Class<T> responseType) {
    if (session == null || !session.isActive()) {
      throw new IllegalStateException("An active SofaScore session is required");
    }
    if (responseType == null) {
      throw new IllegalArgumentException("responseType must not be null");
    }
    SofaScoreApiResponse response = session.fetch(endpoint);
    if (response.status() < 200 || response.status() >= 300) {
      throw new SofaScoreFetchException(
          "SofaScore endpoint returned HTTP " + response.status() + ": " + endpoint);
    }
    try {
      return objectMapper.readValue(response.body(), responseType);
    } catch (Exception exception) {
      throw new SofaScoreFetchException("Failed to deserialize SofaScore endpoint " + endpoint, exception);
    }
  }

  private Page sessionPage(SofaScoreSession session) {
    if (session instanceof SofaScoreSessionImpl implementation) {
      return implementation.page();
    }
    throw new IllegalStateException("Unsupported SofaScore session implementation");
  }
}
