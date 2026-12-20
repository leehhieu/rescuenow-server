package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.SocketTimeoutException;

import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.json.JsonMapper;

class GeminiLlmClientTest {

    private static final String URL =
            "https://gemini.test/v1beta/models/gemini-test-model:generateContent";
    private static final String KEY = "test-key-123";

    private MockRestServiceServer server;
    private GeminiLlmClient client;
    private LlmPrompt prompt;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new GeminiLlmClient(builder, JsonMapper.builder().build(), "https://gemini.test", KEY,
                "gemini-test-model", null);
        prompt = new PromptBuilder().build(new ClassificationInput("Xe bị thủng lốp", VehicleType.MOTORBIKE));
    }

    private static void assertReason(Runnable call, FallbackReason reason) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(LlmUnavailableException.class,
                e -> assertThat(e.reason()).isEqualTo(reason));
    }

    @Test
    void sampleResponse_returnsGeneratedJsonText_andSendsKeyInHeaderNotUrl() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(GeminiLlmClient.API_KEY_HEADER, KEY))
                .andExpect(request -> assertThat(request.getURI().toString()).doesNotContain(KEY).doesNotContain("key="))
                .andExpect(jsonPath("$.generationConfig.temperature").value(0))
                .andExpect(jsonPath("$.generationConfig.responseMimeType").value("application/json"))
                .andExpect(jsonPath("$.generationConfig.responseJsonSchema.properties.category.enum[0]").value("TIRE"))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig").doesNotExist())
                .andExpect(jsonPath("$.contents[0].parts[0].text").value(org.hamcrest.Matchers.containsString(
                        "Xe bị thủng lốp")))
                .andRespond(withSuccess("""
                        {"candidates": [{"content": {"role": "model", "parts": [
                            {"text": "{\\"category\\":\\"TIRE\\"}"}]}, "finishReason": "STOP"}],
                         "usageMetadata": {"totalTokenCount": 420}}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.complete(prompt)).isEqualTo("{\"category\":\"TIRE\"}");
        server.verify();
    }

    @Test
    void thoughtParts_areSkipped() {
        server.expect(requestTo(URL)).andRespond(withSuccess("""
                {"candidates": [{"content": {"parts": [
                    {"text": "suy nghĩ...", "thought": true}, {"text": "{}"}]}}]}
                """, MediaType.APPLICATION_JSON));
        assertThat(client.complete(prompt)).isEqualTo("{}");
    }

    @Test
    void quotaExceeded429_isHttpError() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\": {\"code\": 429, \"status\": \"RESOURCE_EXHAUSTED\"}}"));
        assertReason(() -> client.complete(prompt), FallbackReason.HTTP_ERROR);
    }

    @Test
    void serverError_isHttpError() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        assertReason(() -> client.complete(prompt), FallbackReason.HTTP_ERROR);
    }

    @Test
    void missingCandidates_isInvalidResponse() {
        server.expect(requestTo(URL)).andRespond(withSuccess(
                "{\"promptFeedback\": {\"blockReason\": \"SAFETY\"}}", MediaType.APPLICATION_JSON));
        assertReason(() -> client.complete(prompt), FallbackReason.INVALID_RESPONSE);
    }

    @Test
    void nonJsonBody_isInvalidResponse() {
        server.expect(requestTo(URL)).andRespond(withSuccess("<html>oops</html>", MediaType.TEXT_HTML));
        assertReason(() -> client.complete(prompt), FallbackReason.INVALID_RESPONSE);
    }

    @Test
    void readTimeout_isTimeout() {
        server.expect(requestTo(URL)).andRespond(request -> {
            throw new SocketTimeoutException("Read timed out");
        });
        assertReason(() -> client.complete(prompt), FallbackReason.TIMEOUT);
    }

    @Test
    void thinkingLevel_isSentOnlyWhenConfigured() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer thinkingServer = MockRestServiceServer.bindTo(builder).build();
        GeminiLlmClient thinkingClient = new GeminiLlmClient(builder, JsonMapper.builder().build(),
                "https://gemini.test", KEY, "gemini-test-model", "MINIMAL");
        thinkingServer.expect(requestTo(URL))
                .andExpect(jsonPath("$.generationConfig.thinkingConfig.thinkingLevel").value("MINIMAL"))
                .andRespond(withSuccess("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{}\"}]}}]}",
                        MediaType.APPLICATION_JSON));
        assertThat(thinkingClient.complete(prompt)).isEqualTo("{}");
    }

    @Test
    void multiTurnPrompt_sendsUserAndModelRolesInOrder() {
        LlmPrompt chat = new LlmPrompt("chỉ dẫn", java.util.List.of(
                new LlmPrompt.Turn(LlmPrompt.Role.USER, "xe chết máy"),
                new LlmPrompt.Turn(LlmPrompt.Role.MODEL, "Xe còn nổ không?"),
                new LlmPrompt.Turn(LlmPrompt.Role.USER, "không nổ")), java.util.Map.of("type", "object"));
        server.expect(requestTo(URL))
                .andExpect(jsonPath("$.contents.length()").value(3))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[2].role").value("user"))
                .andExpect(jsonPath("$.contents[2].parts[0].text").value("không nổ"))
                .andRespond(withSuccess("""
                        {"candidates": [{"content": {"parts": [{"text": "{}"}]}}]}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.complete(chat)).isEqualTo("{}");
        server.verify();
    }

    @Test
    void promptMustEndWithUserTurn() {
        assertThatThrownBy(() -> new LlmPrompt("x", java.util.List.of(
                new LlmPrompt.Turn(LlmPrompt.Role.MODEL, "chào")), java.util.Map.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
