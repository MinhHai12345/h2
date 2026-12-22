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

class TelegramBotApiAdapterTest {

  @Test
  void publishesMessageAndReturnsTelegramMessageIdentity() {
    AtomicReference<String> requestUri = new AtomicReference<>();
    WebClient.Builder builder =
        WebClient.builder()
            .exchangeFunction(
                request -> {
                  requestUri.set(request.url().toString());
                  return Mono.just(
                      ClientResponse.create(HttpStatus.OK)
                          .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                          .body("{\"ok\":true,\"result\":{\"message_id\":9876}}")
                          .build());
                });

    TelegramBotApiAdapter adapter =
        new TelegramBotApiAdapter(builder, "123:test-token", "@h2football", 5000);
    PublicationDeliveryResult result =
        adapter.publish(
            "@h2football", new PublicationContent("Match insight", "xG analysis", null));

    assertTrue(result.delivered());
    assertEquals("9876", result.externalPostId());
    assertTrue(requestUri.get().contains("/bot123:test-token/sendMessage"));
  }

  @Test
  void mapsTelegramRetryAfterToNormalizedDeliveryResult() {
    WebClient.Builder builder =
        WebClient.builder()
            .exchangeFunction(
                request ->
                    Mono.just(
                        ClientResponse.create(HttpStatus.TOO_MANY_REQUESTS)
                            .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                            .body(
                                "{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\","
                                    + "\"parameters\":{\"retry_after\":30}}")
                            .build()));

    TelegramBotApiAdapter adapter =
        new TelegramBotApiAdapter(builder, "123:test-token", "@h2football", 5000);
    PublicationDeliveryResult result =
        adapter.publish(
            "@h2football", new PublicationContent("Match insight", "xG analysis", null));

    assertEquals(PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE, result.outcome());
    assertEquals(429, result.httpStatus());
    assertEquals(30L, result.retryAfterSeconds());
  }
}
