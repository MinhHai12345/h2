package com.h2football.module.content.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class OpenAiCompatibleContentGenerationProviderTest {
  private WebClient.Builder builder;
  private WebClient client;
  private WebClient.RequestBodyUriSpec request;
  private WebClient.RequestBodySpec requestBody;
  private WebClient.RequestHeadersSpec<?> headers;
  private WebClient.ResponseSpec response;
  private OpenAiCompatibleContentGenerationProvider provider;
  private final ObjectMapper mapper = new ObjectMapper();

  @BeforeEach
  void setUp() {
    builder = mock(WebClient.Builder.class);
    client = mock(WebClient.class);
    request = mock(WebClient.RequestBodyUriSpec.class);
    requestBody = mock(WebClient.RequestBodySpec.class);
    headers = mock(WebClient.RequestHeadersSpec.class);
    response = mock(WebClient.ResponseSpec.class);
    when(builder.baseUrl("https://llm.example/v1")).thenReturn(builder);
    when(builder.build()).thenReturn(client);
    when(client.post()).thenReturn(request);
    when(request.uri("chat/completions")).thenReturn(requestBody);
    when(requestBody.header(anyString(), any(String[].class))).thenReturn(requestBody);
    when(requestBody.contentType(MediaType.APPLICATION_JSON)).thenReturn(requestBody);
    doReturn(headers).when(requestBody).bodyValue(any());
    when(headers.retrieve()).thenReturn(response);
    provider =
        new OpenAiCompatibleContentGenerationProvider(
            builder,
            mapper,
            "https://llm.example/v1",
            "test-secret",
            "test-model",
            "test-provider",
            2000,
            1000);
  }

  @Test
  void parsesStructuredTitleAndBodyFromChatCompletion() throws Exception {
    JsonNode payload =
        mapper.readTree(
            """
        {
          "choices": [
            {"message": {"content": "{\\"title\\":\\"Phân tích dữ liệu trận đấu\\",\\"body\\":\\"xG 1.65 - 1.10\\"}"}}
          ],
          "usage": {"prompt_tokens": 123, "completion_tokens": 45}
        }
        """);
    when(response.bodyToMono(String.class)).thenReturn(Mono.just(payload.toString()));

    ContentGenerationProvider.GeneratedContent generated =
        provider.generate(
            new ContentGenerationProvider.GenerationRequest(
                "vi",
                "MATCH_PREVIEW",
                "Home FC vs Away FC",
                "Baseline title",
                "Baseline body",
                List.of(
                    new ContentGenerationProvider.EvidenceItem(
                        "home_xg", "xG chủ nhà", "1.65", "homeExpectedGoals"))));

    assertThat(generated.title()).isEqualTo("Phân tích dữ liệu trận đấu");
    assertThat(generated.body()).contains("1.65 - 1.10");
    assertThat(generated.provider()).isEqualTo("test-provider");
    assertThat(generated.model()).isEqualTo("test-model");
    assertThat(generated.promptTokens()).isEqualTo(123);
    assertThat(generated.completionTokens()).isEqualTo(45);
    verify(requestBody).header(HttpHeaders.AUTHORIZATION, "Bearer test-secret");
  }

  @Test
  void rejectsMalformedCompletionStructure() throws Exception {
    JsonNode payload =
        mapper.readTree(
            """
        {"choices":[{"message":{"content":"not-json"}}]}
        """);
    when(response.bodyToMono(String.class)).thenReturn(Mono.just(payload.toString()));

    assertThatThrownBy(
            () ->
                provider.generate(
                    new ContentGenerationProvider.GenerationRequest(
                        "vi",
                        "MATCH_PREVIEW",
                        "Home FC vs Away FC",
                        "Baseline title",
                        "Baseline body",
                        List.of(
                            new ContentGenerationProvider.EvidenceItem(
                                "home_xg", "xG chủ nhà", "1.65", "homeExpectedGoals")))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invalid content structure");
  }

  @Test
  void rejectsGenerationWithoutEvidenceBeforeCallingRemoteProvider() {
    assertThatThrownBy(
            () ->
                provider.generate(
                    new ContentGenerationProvider.GenerationRequest(
                        "vi",
                        "MATCH_PREVIEW",
                        "Home FC vs Away FC",
                        "Baseline title",
                        "Baseline body",
                        List.of())))
        .isInstanceOf(IllegalArgumentException.class);
    verify(client, never()).post();
  }
}
