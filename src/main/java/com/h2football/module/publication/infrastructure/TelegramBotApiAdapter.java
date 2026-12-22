package com.h2football.module.publication.infrastructure;

import com.fasterxml.jackson.databind.JsonNode;
import com.h2football.module.publication.application.PublicationChannelAdapter;
import com.h2football.module.publication.application.PublicationContent;
import com.h2football.module.publication.application.PublicationDeliveryResult;
import com.h2football.module.publication.application.PublicationPlatform;
import com.h2football.module.publication.application.TelegramPublishResult;
import com.h2football.module.publication.application.TelegramPublisher;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

@Component
public class TelegramBotApiAdapter implements TelegramPublisher, PublicationChannelAdapter {
  private final WebClient webClient;
  private final String botToken;
  private final String channelId;
  private final Duration timeout;

  public TelegramBotApiAdapter(
      WebClient.Builder builder,
      @Value("${app.social.telegram.bot-token:}") String botToken,
      @Value("${app.social.telegram.channel-id:}") String channelId,
      @Value("${app.social.telegram.timeout-millis:15000}") long timeoutMillis) {
    if (timeoutMillis < 1000 || timeoutMillis > 120000) {
      throw new IllegalArgumentException("Telegram timeout must be between 1000 and 120000 ms");
    }
    this.webClient = builder.build();
    this.botToken = botToken;
    this.channelId = channelId;
    this.timeout = Duration.ofMillis(timeoutMillis);
  }

  public String getChannelId() {
    return channelId;
  }

  @Override
  public PublicationPlatform platform() {
    return PublicationPlatform.TELEGRAM;
  }

  @Override
  public boolean isConfigured() {
    return botToken != null && !botToken.isBlank();
  }

  @Override
  public TelegramPublishResult publish(String text) {
    if (!isConfigured()) {
      return new TelegramPublishResult(
          false,
          true,
          null,
          null,
          "TELEGRAM_NOT_CONFIGURED",
          "Telegram bot token is not configured");
    }
    if (!isValidDestination(channelId)) {
      return new TelegramPublishResult(
          false,
          true,
          null,
          null,
          "TELEGRAM_INVALID_DESTINATION",
          "A valid Telegram chat id or channel username is required");
    }
    return send(channelId, text);
  }

  @Override
  public PublicationDeliveryResult publish(String destination, PublicationContent content) {
    if (!isConfigured()) {
      return failure("TELEGRAM_NOT_CONFIGURED", "Telegram bot token is not configured");
    }
    if (!isValidDestination(destination)) {
      return failure(
          "TELEGRAM_INVALID_DESTINATION",
          "A valid Telegram chat id or channel username is required");
    }
    if (content == null) {
      return failure("TELEGRAM_INVALID_CONTENT", "Publication content is required");
    }

    TelegramPublishResult result = send(destination, content.plainText());
    if (result.delivered()) {
      return new PublicationDeliveryResult(
          PublicationDeliveryResult.Outcome.DELIVERED,
          String.valueOf(result.messageId()),
          result.httpStatus(),
          null,
          result.responseSummary());
    }
    return new PublicationDeliveryResult(
        result.definitiveFailure()
            ? PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE
            : PublicationDeliveryResult.Outcome.DELIVERY_UNKNOWN,
        null,
        result.httpStatus(),
        result.errorCode(),
        result.responseSummary(),
        result.retryAfterSeconds());
  }

  private TelegramPublishResult send(String destination, String text) {
    if (text == null || text.isBlank()) {
      return new TelegramPublishResult(
          false, true, null, null, "TELEGRAM_EMPTY_MESSAGE", "Telegram message text is required");
    }
    if (text.codePointCount(0, text.length()) > 4096) {
      return new TelegramPublishResult(
          false,
          true,
          null,
          null,
          "TELEGRAM_MESSAGE_TOO_LONG",
          "Telegram message exceeds the 4096-character Bot API limit");
    }
    return webClient
        .post()
        .uri("https://api.telegram.org/bot" + botToken + "/sendMessage")
        .bodyValue(new SendMessageRequest(destination, text, true))
        .exchangeToMono(
            response ->
                response
                    .bodyToMono(JsonNode.class)
                    .defaultIfEmpty(
                        com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode())
                    .map(body -> toResult(response.statusCode(), body)))
        .block(timeout);
  }

  private TelegramPublishResult toResult(HttpStatusCode status, JsonNode body) {
    boolean ok = body.path("ok").asBoolean(false);
    Integer httpStatus = status.value();
    if (status.is2xxSuccessful() && ok) {
      long messageId = body.path("result").path("message_id").asLong(0);
      if (messageId > 0) {
        return new TelegramPublishResult(
            true, false, messageId, httpStatus, null, "Telegram accepted the message");
      }
      return new TelegramPublishResult(
          false,
          false,
          null,
          httpStatus,
          "TELEGRAM_RESPONSE_INCOMPLETE",
          "Telegram returned success without a message id");
    }

    String errorCode =
        body.path("error_code").isNumber()
            ? "TELEGRAM_" + body.path("error_code").asInt()
            : "TELEGRAM_HTTP_" + httpStatus;
    String description = body.path("description").asText("Telegram API returned an error");
    boolean definitiveFailure = status.is4xxClientError() || (status.is2xxSuccessful() && !ok);
    long retryAfter = body.path("parameters").path("retry_after").asLong(0);
    return new TelegramPublishResult(
        false,
        definitiveFailure,
        null,
        httpStatus,
        errorCode,
        description,
        retryAfter > 0 ? retryAfter : null);
  }

  private boolean isValidDestination(String destination) {
    return destination != null
        && (destination.matches("-?[0-9]{1,20}") || destination.matches("@[A-Za-z0-9_]{5,32}"));
  }

  private PublicationDeliveryResult failure(String code, String message) {
    return new PublicationDeliveryResult(
        PublicationDeliveryResult.Outcome.DEFINITIVE_FAILURE, null, null, code, message);
  }

  private record SendMessageRequest(
      String chat_id, String text, boolean disable_web_page_preview) {}
}
