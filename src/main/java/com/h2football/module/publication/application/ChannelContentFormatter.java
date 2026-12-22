package com.h2football.module.publication.application;

public interface ChannelContentFormatter {
  String format(PublicationPlatform platform, PublicationContent content);
}
