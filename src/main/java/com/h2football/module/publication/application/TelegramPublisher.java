package com.h2football.module.publication.application;

public interface TelegramPublisher {
  TelegramPublishResult publish(String text);
}
