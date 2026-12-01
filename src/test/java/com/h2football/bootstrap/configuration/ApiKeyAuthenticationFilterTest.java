package com.h2football.bootstrap.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

class ApiKeyAuthenticationFilterTest {
  @Test
  void acceptsMatchingKey() throws Exception {
    var filter = new ApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", "secret");
    var request = new MockHttpServletRequest();
    request.addHeader("X-Ingestion-Admin-Key", "secret");
    var response = new MockHttpServletResponse();
    var chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    verify(chain).doFilter(request, response);
    assertThat(response.getStatus()).isEqualTo(200);
  }

  @Test
  void rejectsWrongKey() throws Exception {
    var filter = new ApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", "secret");
    var request = new MockHttpServletRequest();
    request.addHeader("X-Ingestion-Admin-Key", "wrong");
    var response = new MockHttpServletResponse();
    var chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getContentAsString()).contains("Invalid ingestion admin key");
    verifyNoInteractions(chain);
  }

  @Test
  void disabledWhenKeyNotConfigured() throws Exception {
    var filter = new ApiKeyAuthenticationFilter();
    ReflectionTestUtils.setField(filter, "configuredApiKey", "");
    var request = new MockHttpServletRequest();
    var response = new MockHttpServletResponse();
    var chain = mock(FilterChain.class);

    filter.doFilterInternal(request, response, chain);

    assertThat(response.getStatus()).isEqualTo(503);
    assertThat(response.getContentAsString()).contains("API access is disabled");
    verifyNoInteractions(chain);
  }
}
