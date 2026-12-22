package com.h2football.configuration;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Protects publication dispatch and reconciliation APIs with a dedicated administrative key. */
@Component
public class PublicationApiKeyAuthenticationFilter extends OncePerRequestFilter {
  private static final String API_KEY_HEADER = "X-Publication-Admin-Key";

  @Value("${app.social.publication.operations.api-key:}")
  private String configuredApiKey;

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    return !request.getRequestURI().startsWith("/api/fb/publications/");
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      reject(
          response,
          HttpStatus.SERVICE_UNAVAILABLE,
          "Publication API is disabled: configure PUBLICATION_ADMIN_API_KEY.");
      return;
    }

    String suppliedApiKey = request.getHeader(API_KEY_HEADER);
    boolean valid =
        suppliedApiKey != null
            && MessageDigest.isEqual(
                configuredApiKey.getBytes(StandardCharsets.UTF_8),
                suppliedApiKey.getBytes(StandardCharsets.UTF_8));
    if (!valid) {
      reject(response, HttpStatus.UNAUTHORIZED, "Invalid publication admin key.");
      return;
    }
    chain.doFilter(request, response);
  }

  private void reject(
      HttpServletResponse response, HttpStatus status, String message) throws IOException {
    response.setStatus(status.value());
    response.setContentType("application/json");
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setHeader("Cache-Control", "no-store");
    response.getWriter().write("{\"message\":\"" + message + "\"}");
  }
}
