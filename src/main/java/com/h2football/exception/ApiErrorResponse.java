package com.h2football.exception;

import java.time.Instant;

public record ApiErrorResponse(
    Instant timestamp, int status, String code, String message, String path) {}
