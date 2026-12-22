package com.h2football.module.publication.infrastructure;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.h2football.module.publication.application.PublicationContent;
import com.h2football.module.publication.application.PublicationDeliveryResult;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class FacebookPagePublicationAdapterTest {

  @Test
  void publishesPageFeedAndReturnsProviderPostIdentity() {
    AtomicReference<String> requestUri = new AtomicReference<>();
    WebClient.Builder builder =
        WebClient.builder()
            .exchangeFunction(
                request -> {
                  requestUri.set(request.url().toString());
                  return Mono.just(
                      ClientResponse.create(HttpStatus.OK)
                          .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                          .body("{\"id\":\"page_123_post_456\"}")
                          .build());
                });

    FacebookPagePublicationAdapter adapter =
        new FacebookPagePublicationAdapter(builder, "test-page-token", "v27.0", 5000);
    PublicationDeliveryResult result =
        adapter.publish("123456789", new PublicationContent("Match insight", "xG analysis", null));

    assertTrue(result.delivered());
    assertEquals("page_123_post_456", result.externalPostId());
    assertTrue(requestUri.get().contains("/v27.0/123456789/feed"));
  }

  @Test
  void classifiesRateLimitAsDefinitiveFailureWithRetryHint() {
    WebClient.Builder builder =
        WebClient.builder()
            .exchangeFunction(
                request ->
                    Mono.just(
                        ClientResponse.create(HttpStatus.TOO_MANY_REQUESTS)
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                            .header("Retry-After", "45")
                            .body("{\"error\":{\"code\":4,\"message\":\"Rate limit\"}}")
                            .build()));

    FacebookPagePublicationAdapter adapter =
        new FacebookPagePublicationAdapter(builder, "test-page-token", "v27.0", 5000);
    PublicationDeliveryResult result =
        adapter.publish("123456789", new PublicationContent("Match insight", "xG analysis", null));

    assertEquals(PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE, result.outcome());
    assertEquals(429, result.httpStatus());
    assertEquals(45L, result.retryAfterSeconds());
  }
}
