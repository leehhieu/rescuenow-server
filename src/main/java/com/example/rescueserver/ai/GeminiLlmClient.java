package com.example.rescueserver.ai;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * {@link LlmClient} cho Google Gemini API (REST {@code v1beta/models/{model}:generateContent}).
 *
 * <ul>
 *   <li>API key đi trong header {@code x-goog-api-key}, <b>không</b> nằm trên URL (tránh lộ trong log truy cập).</li>
 *   <li>{@code temperature = 0}, đầu ra JSON theo schema ({@code responseMimeType = application/json},
 *       {@code responseJsonSchema}). {@code thinkingConfig.thinkingLevel} chỉ gửi khi cấu hình
 *       {@code app.ai.thinking-level} (không phải model nào cũng hỗ trợ).</li>
 *   <li>Ánh xạ lỗi: hết giờ → {@code TIMEOUT}; HTTP 4xx/5xx (kể cả 429 hết hạn mức) và lỗi kết nối →
 *       {@code HTTP_ERROR}; phản hồi thiếu nội dung → {@code INVALID_RESPONSE}.</li>
 * </ul>
 * Timeout kết nối / đọc đặt trên {@code RestClient.Builder} truyền vào ({@link AiConfig}).
 */
public class GeminiLlmClient implements LlmClient {

    static final String API_KEY_HEADER = "x-goog-api-key";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final String thinkingLevel;

    public GeminiLlmClient(RestClient.Builder builder, ObjectMapper objectMapper, String baseUrl, String apiKey,
                           String model, String thinkingLevel) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.thinkingLevel = thinkingLevel == null || thinkingLevel.isBlank() ? null : thinkingLevel.trim();
    }

    @Override
    public String complete(LlmPrompt prompt) {
        String body;
        try {
            body = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", model)
                    .header(API_KEY_HEADER, apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(requestBody(prompt)))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            throw new LlmUnavailableException(FallbackReason.HTTP_ERROR,
                    "Gemini trả HTTP " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            FallbackReason reason = isTimeout(e) ? FallbackReason.TIMEOUT : FallbackReason.HTTP_ERROR;
            throw new LlmUnavailableException(reason, "Không gọi được Gemini: " + e.getMessage(), e);
        }
        return extractText(body);
    }

    Map<String, Object> requestBody(LlmPrompt prompt) {
        Map<String, Object> generationConfig = new LinkedHashMap<>();
        generationConfig.put("temperature", 0);
        generationConfig.put("responseMimeType", "application/json");
        generationConfig.put("responseJsonSchema", prompt.responseSchema());
        if (thinkingLevel != null) {
            generationConfig.put("thinkingConfig", Map.of("thinkingLevel", thinkingLevel));
        }
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("systemInstruction", Map.of("parts", List.of(Map.of("text", prompt.systemInstruction()))));
        request.put("contents", prompt.turns().stream()
                .map(turn -> Map.of("role", turn.role() == LlmPrompt.Role.USER ? "user" : "model",
                        "parts", List.of(Map.of("text", turn.text()))))
                .toList());
        request.put("generationConfig", generationConfig);
        return request;
    }

    /** Lấy {@code candidates[0].content.parts[*].text} đầu tiên không phải phần "thought". */
    String extractText(String body) {
        JsonNode root;
        try {
            root = objectMapper.readTree(body == null ? "" : body);
        } catch (JacksonException e) {
            throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Phản hồi Gemini không phải JSON", e);
        }
        JsonNode parts = root.path("candidates").path(0).path("content").path("parts");
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                JsonNode text = part.path("text");
                if (text.isString() && !part.path("thought").asBoolean(false) && !text.stringValue().isBlank()) {
                    return text.stringValue();
                }
            }
        }
        String blockReason = root.path("promptFeedback").path("blockReason").asString("");
        throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE,
                "Phản hồi Gemini không có nội dung" + (blockReason.isEmpty() ? "" : " (bị chặn: " + blockReason + ")"));
    }

    private static boolean isTimeout(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof SocketTimeoutException || t instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}
