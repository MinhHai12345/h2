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

class ContentApiKeyAuthenticationFilterTest {
  @Test
  void acceptsMatchingContentKey() throws Exception {
    ContentApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = contentRequest();
    request.addHeader("X-Content-Admin-Key", "secret");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(response.getStatus()).isEqualTo(200);
  }

  @Test
  void rejectsWrongKeyWithoutInvokingTheChain() throws Exception {
    ContentApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = contentRequest();
    request.addHeader("X-Content-Admin-Key", "wrong");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("Invalid content admin key");
    assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
    verifyNoInteractions(chain);
  }

  @Test
  void disablesContentApiWhenNoKeyIsConfigured() throws Exception {
    ContentApiKeyAuthenticationFilter filter = configuredFilter("");
    MockHttpServletRequest request = contentRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("Content API is disabled");
    verifyNoInteractions(chain);
  }

  @Test
  void doesNotFilterOtherApplicationPaths() {
    ContentApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/fb/publications/12");

    assertThat(filter.shouldNotFilter(request)).isTrue();
  }

  private ContentApiKeyAuthenticationFilter configuredFilter(String key) {
    ContentApiKeyAuthenticationFilter filter = new ContentApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", key);
    return filter;
  }

  private MockHttpServletRequest contentRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/fb/content/drafts");
    return request;
  }
}
