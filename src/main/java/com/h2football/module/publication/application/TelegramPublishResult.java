package com.h2football.module.publication.application;

public record TelegramPublishResult(
    boolean delivered,
    boolean definitiveFailure,
    Long messageId,
    Integer httpStatus,
    String errorCode,
    String responseSummary) {}
