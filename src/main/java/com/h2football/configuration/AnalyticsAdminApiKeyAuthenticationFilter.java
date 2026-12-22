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

/** Protects state-changing model governance operations with a dedicated analytics key. */
@Component
public class AnalyticsAdminApiKeyAuthenticationFilter extends OncePerRequestFilter {
  private static final String API_KEY_HEADER = "X-Analytics-Admin-Key";

  @Value("${app.analytics.operations.api-key:}")
  private String configuredApiKey;

  @Override
  protected boolean shouldNotFilter(HttpServletRequest request) {
    String method = request.getMethod();
    String path = request.getRequestURI();
    boolean monitoringExecution = "GET".equalsIgnoreCase(method)
        && path.matches("/api/v1/seasons/\\d+/model-monitoring");
    boolean stateChangingMethod = "POST".equalsIgnoreCase(method)
        || "PUT".equalsIgnoreCase(method)
        || "PATCH".equalsIgnoreCase(method)
        || "DELETE".equalsIgnoreCase(method);
    if (!monitoringExecution && !stateChangingMethod) return true;
    return !(monitoringExecution
        || path.matches("/api/v1/model-registry/[^/]+/challengers")
        || path.matches("/api/v1/model-registry/[^/]+/rollback")
        || path.matches("/api/v1/model-governance/promotions")
        || path.matches("/api/v1/model-governance/artifacts")
        || path.matches("/api/v1/model-governance/promotions/\\d+/(approve|reject|execute)")
        || path.matches("/api/v1/seasons/\\d+/model-evaluation/rebuild")
        || path.matches(
            "/api/v1/seasons/\\d+/model-monitoring/alerts/\\d+/(acknowledge|resolve)"));
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    if (configuredApiKey == null || configuredApiKey.isBlank()) {
      reject(
          response,
          HttpStatus.SERVICE_UNAVAILABLE,
          "Analytics administration is disabled: configure ANALYTICS_ADMIN_API_KEY.");
      return;
    }

    String suppliedApiKey = request.getHeader(API_KEY_HEADER);
    boolean valid =
        suppliedApiKey != null
            && MessageDigest.isEqual(
                configuredApiKey.getBytes(StandardCharsets.UTF_8),
                suppliedApiKey.getBytes(StandardCharsets.UTF_8));
    if (!valid) {
      reject(response, HttpStatus.UNAUTHORIZED, "Invalid analytics admin key.");
      return;
    }

    chain.doFilter(request, response);
  }

  private void reject(HttpServletResponse response, HttpStatus status, String message)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType("application/json");
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    response.setHeader("Cache-Control", "no-store");
    response.getWriter().write("{\"message\":\"" + message + "\"}");
  }
}
