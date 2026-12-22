package com.h2football.module.publication.application;

import org.springframework.stereotype.Component;

@Component
public class DefaultChannelContentFormatter implements ChannelContentFormatter {
  private static final int TELEGRAM_MAX_CODE_POINTS = 4096;

  @Override
  public String format(PublicationPlatform platform, PublicationContent content) {
    if (platform == null || content == null) {
      throw new IllegalArgumentException("Platform and content are required");
    }

    String title = normalize(content.title());
    String body = normalize(content.body());
    String formatted =
        switch (platform) {
          case TELEGRAM, FACEBOOK -> title + "\n\n" + body;
          case YOUTUBE, TIKTOK -> title;
        };

    if (platform == PublicationPlatform.TELEGRAM
        && formatted.codePointCount(0, formatted.length()) > TELEGRAM_MAX_CODE_POINTS) {
      throw new IllegalArgumentException(
          "Telegram message exceeds the 4096-character Bot API limit; shorten the content before dispatch");
    }
    return formatted;
  }

  private String normalize(String value) {
    return value == null ? "" : value.replace("\r\n", "\n").trim();
  }
}
