package com.h2football.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

class AnalyticsAdminApiKeyAuthenticationFilterTest {
  @Test
  void acceptsValidKeyForModelPromotion() throws Exception {
    var filter = configuredFilter("analytics-secret");
    var request = request("POST", "/api/v1/model-governance/promotions/5/execute");
    request.addHeader("X-Analytics-Admin-Key", "analytics-secret");
    var response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(200);
    verify(chain).doFilter(request, response);
  }

  @Test
  void rejectsInvalidKeyWithoutCallingApplication() throws Exception {
    var filter = configuredFilter("analytics-secret");
    var request = request("POST", "/api/v1/seasons/10/model-evaluation/rebuild");
    request.addHeader("X-Analytics-Admin-Key", "wrong");
    var response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
    assertThat(response.getContentAsString()).contains("Invalid analytics admin key");
    verifyNoInteractions(chain);
  }

  @Test
  void failsClosedWhenAdminKeyIsNotConfigured() throws Exception {
    var filter = configuredFilter("");
    var request = request("POST", "/api/v1/model-registry/SOFASCORE/rollback");
    var response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("ANALYTICS_ADMIN_API_KEY");
    verifyNoInteractions(chain);
  }

  @Test
  void doesNotProtectReadOnlyModelEndpoints() {
    var filter = configuredFilter("analytics-secret");

    assertThat(filter.shouldNotFilter(request("GET", "/api/v1/model-registry/SOFASCORE")))
        .isTrue();
    assertThat(filter.shouldNotFilter(request("GET", "/api/v1/seasons/10/model-monitoring/alerts")))
        .isTrue();
  }

  @Test
  void doesNotProtectUnrelatedAnalyticsOrApplicationRoutes() {
    var filter = configuredFilter("analytics-secret");

    assertThat(filter.shouldNotFilter(request("POST", "/api/v1/matches/10/analytics")))
        .isTrue();
    assertThat(filter.shouldNotFilter(request("POST", "/api/fb/publications/10/retry")))
        .isTrue();
  }

  @Test
  void protectsMonitoringExecutionBecauseItPersistsRunsAndMayTriggerRollback() {
    var filter = configuredFilter("analytics-secret");
    assertThat(filter.shouldNotFilter(request("GET", "/api/v1/seasons/10/model-monitoring")))
        .isFalse();
  }

  @Test
  void protectsModelMonitoringAlertTransitions() {
    var filter = configuredFilter("analytics-secret");

    assertThat(
            filter.shouldNotFilter(
                request(
                    "POST",
                    "/api/v1/seasons/10/model-monitoring/alerts/42/acknowledge")))
        .isFalse();
    assertThat(
            filter.shouldNotFilter(
                request("POST", "/api/v1/seasons/10/model-monitoring/alerts/42/resolve")))
        .isFalse();
  }

  private AnalyticsAdminApiKeyAuthenticationFilter configuredFilter(String key) {
    var filter = new AnalyticsAdminApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", key);
    return filter;
  }

  private MockHttpServletRequest request(String method, String path) {
    var request = new MockHttpServletRequest(method, path);
    request.setRequestURI(path);
    return request;
  }
}
