package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.microsoft.playwright.Page;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SofaScoreSessionImplTest {
  private Page page;
  private SofaScoreSessionImpl session;

  @BeforeEach
  void setUp() {
    page = mock(Page.class);
    session = new SofaScoreSessionImpl(page, 5_000, this, () -> {});
  }

  @Test
  void fetchUsesTheExistingPageAndReturnsHttpResponse() {
    when(page.isClosed()).thenReturn(false);
    when(page.evaluate(anyString(), any()))
        .thenReturn(Map.of("status", 200, "body", "{\"events\":[]}"));

    SofaScoreSession.SofaScoreApiResponse response = session.fetch("/api/v1/events");

    assertThat(response.status()).isEqualTo(200);
    assertThat(response.body()).isEqualTo("{\"events\":[]}");
    verify(page).evaluate(anyString(), any());
  }

  @Test
  void fetchRejectsClosedSession() {
    session.closeFromManager();

    assertThatThrownBy(() -> session.fetch("/api/v1/events"))
        .isInstanceOf(SofaScoreFetchException.class)
        .hasMessageContaining("Failed to fetch");
    verify(page, never()).evaluate(anyString(), any());
  }

  @Test
  void managerCloseClosesOwnedPageOnlyOnce() {
    when(page.isClosed()).thenReturn(false);

    session.closeFromManager();
    session.closeFromManager();

    verify(page).close();
  }

  @Test
  void fetchRejectsBlankEndpoint() {
    when(page.isClosed()).thenReturn(false);

    assertThatThrownBy(() -> session.fetch(" "))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("endpoint");
  }
}
