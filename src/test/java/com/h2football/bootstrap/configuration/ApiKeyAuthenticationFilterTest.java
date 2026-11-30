package com.h2football.bootstrap.configuration;
import static org.mockito.Mockito.*;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
class ApiKeyAuthenticationFilterTest {
 @Test void acceptsMatchingKey() throws Exception {
  var f=new ApiKeyAuthenticationFilter(); ReflectionTestUtils.setField(f,"configuredApiKey","secret");
  var req=mock(HttpServletRequest.class); var res=mock(HttpServletResponse.class); var chain=mock(FilterChain.class);
  when(req.getHeader("X-Ingestion-Admin-Key")).thenReturn("secret"); f.doFilterInternal(req,res,chain);
  verify(chain).doFilter(req,res); verify(res,never()).setStatus(anyInt());
 }
 @Test void rejectsWrongKey() throws Exception {
  var f=new ApiKeyAuthenticationFilter(); ReflectionTestUtils.setField(f,"configuredApiKey","secret");
  var req=mock(HttpServletRequest.class); var res=mock(HttpServletResponse.class); var chain=mock(FilterChain.class);
  when(req.getHeader("X-Ingestion-Admin-Key")).thenReturn("wrong"); f.doFilterInternal(req,res,chain);
  verify(res).setStatus(401); verify(chain,never()).doFilter(req,res);
 }
 @Test void disabledWhenKeyNotConfigured() throws Exception {
  var f=new ApiKeyAuthenticationFilter(); ReflectionTestUtils.setField(f,"configuredApiKey","");
  var req=mock(HttpServletRequest.class); var res=mock(HttpServletResponse.class); var chain=mock(FilterChain.class);
  f.doFilterInternal(req,res,chain); verify(res).setStatus(503); verify(chain,never()).doFilter(req,res);
 }
}