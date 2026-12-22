package com.h2football.module.provider.sofascore.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.microsoft.playwright.Page;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class SofaScoreSessionImplTest {
  private Page page;
  private SofaScoreSessionImpl session;

  @BeforeEach
  void setUp() {
    page = mock(Page.class);
    session = new SofaScoreSessionImpl(page, 5_000, 10_000, this, () -> {});
  }

  @Test
  void prepareLoadsTheRequestedPageAndWaitsForDocumentCompletion() {
    when(page.isClosed()).thenReturn(false);
    when(page.evaluate("() => document.readyState")).thenReturn("complete");
    var spec =
        SofaScorePageSpecs.standings(
            "https://www.sofascore.com", 17, 52186, "england", "premier-league");

    session.prepare(spec);

    InOrder order = inOrder(page);
    order.verify(page).navigate(eq(spec.loadPageUrl()), any(Page.NavigateOptions.class));
    order.verify(page).evaluate("() => document.readyState");
  }

  @Test
  void prepareRejectsAnInactiveSession() {
    session.closeFromManager();

    assertThatThrownBy(
            () ->
                session.prepare(
                    SofaScorePageSpecs.leagueCatalogue("https://www.sofascore.com", "EN")))
        .isInstanceOf(SofaScoreFetchException.class)
        .hasMessageContaining("inactive");
  }

  @Test
  void pageNavigationAndFetchAreOneSerializedOperation() {
    when(page.isClosed()).thenReturn(false);
    when(page.evaluate("() => document.readyState")).thenReturn("complete");
    when(page.evaluate(anyString(), any())).thenReturn(Map.of("status", 200, "body", "{}"));
    var spec = SofaScorePageSpecs.eventDetails("https://www.sofascore.com", 123L, "statistics");

    var response = session.fetch(spec, "/api/v1/event/123/statistics");

    assertThat(response.status()).isEqualTo(200);
    InOrder order = inOrder(page);
    order.verify(page).navigate(eq(spec.loadPageUrl()), any(Page.NavigateOptions.class));
    order.verify(page).evaluate("() => document.readyState");
    order.verify(page).evaluate(anyString(), any());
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
