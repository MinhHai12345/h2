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

class PublicationApiKeyAuthenticationFilterTest {
  @Test
  void acceptsMatchingPublicationKey() throws Exception {
    PublicationApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = publicationRequest();
    request.addHeader("X-Publication-Admin-Key", "secret");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(response.getStatus()).isEqualTo(200);
  }

  @Test
  void rejectsWrongKeyWithoutInvokingTheChain() throws Exception {
    PublicationApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = publicationRequest();
    request.addHeader("X-Publication-Admin-Key", "wrong");
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("Invalid publication admin key");
    assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
    verifyNoInteractions(chain);
  }

  @Test
  void disablesPublicationApiWhenNoKeyIsConfigured() throws Exception {
    PublicationApiKeyAuthenticationFilter filter = configuredFilter("");
    MockHttpServletRequest request = publicationRequest();
    MockHttpServletResponse response = new MockHttpServletResponse();
    FilterChain chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("API is disabled");
    verifyNoInteractions(chain);
  }

  @Test
  void doesNotFilterOtherApplicationPaths() {
    PublicationApiKeyAuthenticationFilter filter = configuredFilter("secret");
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/v1/ingestion/jobs");

    assertThat(filter.shouldNotFilter(request)).isTrue();
  }

  private PublicationApiKeyAuthenticationFilter configuredFilter(String key) {
    PublicationApiKeyAuthenticationFilter filter = new PublicationApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", key);
    return filter;
  }

  private MockHttpServletRequest publicationRequest() {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setRequestURI("/api/fb/publications/channels/FACEBOOK/drafts/12");
    return request;
  }
}
