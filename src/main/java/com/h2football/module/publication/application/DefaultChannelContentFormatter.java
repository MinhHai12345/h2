package com.h2football.module.publication.application;

import org.springframework.stereotype.Component;

@Component
public class DefaultChannelContentFormatter implements ChannelContentFormatter {
  @Override
  public String format(PublicationPlatform platform, PublicationContent content) {
    String title = content.title().trim();
    String body = content.body().trim();
    return switch (platform) {
      case TELEGRAM -> title + "\n\n" + body;
      case FACEBOOK -> title + "\n\n" + body;
      case YOUTUBE -> title;
      case TIKTOK -> title;
    };
  }
}
