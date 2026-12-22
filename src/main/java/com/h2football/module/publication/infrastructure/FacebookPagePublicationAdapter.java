package com.h2football.module.publication.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.h2football.module.publication.application.PublicationChannelAdapter;
import com.h2football.module.publication.application.PublicationContent;
import com.h2football.module.publication.application.PublicationDeliveryResult;
import com.h2football.module.publication.application.PublicationPlatform;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import reactor.core.publisher.Mono;

/** Publishes text posts to a Facebook Page using the Page Feed Graph API. */
@Component
public class FacebookPagePublicationAdapter implements PublicationChannelAdapter {
  private final WebClient client;
  private final String pageAccessToken;
  private final String graphVersion;
  private final Duration timeout;

  public FacebookPagePublicationAdapter(
      WebClient.Builder builder,
      @Value("${app.social.facebook.page-access-token:}") String pageAccessToken,
      @Value("${app.social.facebook.graph-version:v27.0}") String graphVersion,
      @Value("${app.social.facebook.timeout-millis:15000}") long timeoutMillis) {
    if (timeoutMillis < 1000 || timeoutMillis > 120000) {
      throw new IllegalArgumentException("Facebook timeout must be between 1000 and 120000 ms");
    }
    this.client = builder.build();
    this.pageAccessToken = pageAccessToken;
    this.graphVersion = graphVersion;
    this.timeout = Duration.ofMillis(timeoutMillis);
  }

  @Override
  public PublicationPlatform platform() {
    return PublicationPlatform.FACEBOOK;
  }

  @Override
  public boolean isConfigured() {
    return pageAccessToken != null
        && !pageAccessToken.isBlank()
        && graphVersion != null
        && graphVersion.matches("v[0-9]+\\.[0-9]+");
  }

  @Override
  public PublicationDeliveryResult publish(String pageId, PublicationContent content) {
    if (!isConfigured()) {
      return failure("FACEBOOK_NOT_CONFIGURED", "Facebook Page credentials are not configured");
    }
    if (pageId == null || !pageId.matches("[0-9]{5,32}")) {
      return failure("FACEBOOK_INVALID_PAGE_ID", "A numeric Facebook Page id is required");
    }
    if (content == null) {
      return failure("FACEBOOK_INVALID_CONTENT", "Publication content is required");
    }

    try {
      return client
          .post()
          .uri("https://graph.facebook.com/" + graphVersion + "/" + pageId + "/feed")
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(
              BodyInserters.fromFormData("message", content.plainText())
                  .with("access_token", pageAccessToken))
          .exchangeToMono(
              response ->
                  response
                      .bodyToMono(JsonNode.class)
                      .defaultIfEmpty(
                          com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode())
                      .map(
                          body ->
                              toResult(
                                  response.statusCode(),
                                  body,
                                  response.headers().asHttpHeaders().getFirst("Retry-After"))))
          .onErrorResume(
              WebClientRequestException.class,
              error ->
                  Mono.just(
                      new PublicationDeliveryResult(
                          PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
                          null,
                          null,
                          "FACEBOOK_TRANSPORT_UNKNOWN",
                          "Connection ended without a definitive provider response")))
          .block(timeout);
    } catch (RuntimeException exception) {
      return new PublicationDeliveryResult(
          PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
          null,
          null,
          "FACEBOOK_TRANSPORT_UNKNOWN",
          "Connection ended without a definitive provider response");
    }
  }

  private PublicationDeliveryResult toResult(
      HttpStatusCode status, JsonNode body, String retryAfterHeader) {
    Integer httpStatus = status.value();
    String externalPostId = body.path("id").asText(null);
    if (status.is2xxSuccessful() && externalPostId != null && !externalPostId.isBlank()) {
      return new PublicationDeliveryResult(
          PublicationDeliveryResult.Outcome.DELIVERED,
          externalPostId,
          httpStatus,
          null,
          "Facebook Page accepted the post");
    }

    boolean definitiveFailure = status.is4xxClientError();
    String errorCode =
        body.path("error").path("code").isNumber()
            ? "FACEBOOK_" + body.path("error").path("code").asInt()
            : "FACEBOOK_HTTP_" + httpStatus;
    String message =
        body.path("error").path("message").asText("Facebook Graph API returned no post id");
    return new PublicationDeliveryResult(
        definitiveFailure
            ? PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE
            : PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
        null,
        httpStatus,
        errorCode,
        message,
        parseRetryAfter(retryAfterHeader));
  }

  private PublicationDeliveryResult failure(String code, String message) {
    return new PublicationDeliveryResult(
        PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE, null, null, code, message);
  }

  private Long parseRetryAfter(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      long seconds = Long.parseLong(value.trim());
      return seconds > 0 ? seconds : null;
    } catch (NumberFormatException exception) {
      return null;
    }
  }
}
