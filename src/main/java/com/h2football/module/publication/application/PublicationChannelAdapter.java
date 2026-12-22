package com.h2football.module.publication.application;

public interface PublicationChannelAdapter {
  PublicationPlatform platform();

  boolean isConfigured();

  PublicationDeliveryResult publish(String destination, PublicationContent content);
}
