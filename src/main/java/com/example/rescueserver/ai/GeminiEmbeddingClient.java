package com.example.rescueserver.ai;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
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
 * {@link EmbeddingClient} cho Gemini API (REST {@code v1beta/models/{model}:batchEmbedContents}). API key đi trong
 * header như {@link GeminiLlmClient}; số chiều đặt bằng {@code outputDimensionality}; vector trả về được chuẩn hoá
 * L2 lại (model {@code gemini-embedding-001} không tự chuẩn hoá khi cắt chiều). Model mới không nhận
 * {@code taskType} nên lớp gọi tự thêm tiền tố nhiệm vụ vào văn bản.
 */
public class GeminiEmbeddingClient implements EmbeddingClient {

    /** Giới hạn số văn bản một lần gọi batch (chia nhỏ nếu nhiều hơn). */
    static final int MAX_BATCH = 100;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String model;
    private final int dimensions;

    public GeminiEmbeddingClient(RestClient.Builder builder, ObjectMapper objectMapper, String baseUrl, String apiKey,
                                 String model, int dimensions) {
        this.restClient = builder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.model = model;
        this.dimensions = dimensions;
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        List<float[]> out = new ArrayList<>(texts.size());
        for (int from = 0; from < texts.size(); from += MAX_BATCH) {
            out.addAll(embedBatch(texts.subList(from, Math.min(texts.size(), from + MAX_BATCH))));
        }
        return out;
    }

    private List<float[]> embedBatch(List<String> texts) {
        String body;
        try {
            body = restClient.post()
                    .uri("/v1beta/models/{model}:batchEmbedContents", model)
                    .header(GeminiLlmClient.API_KEY_HEADER, apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(objectMapper.writeValueAsString(requestBody(texts)))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientResponseException e) {
            throw new LlmUnavailableException(FallbackReason.HTTP_ERROR,
                    "Gemini embedding trả HTTP " + e.getStatusCode().value(), e);
        } catch (ResourceAccessException e) {
            FallbackReason reason = isTimeout(e) ? FallbackReason.TIMEOUT : FallbackReason.HTTP_ERROR;
            throw new LlmUnavailableException(reason, "Không gọi được Gemini embedding: " + e.getMessage(), e);
        }
        return parse(body, texts.size());
    }

    Map<String, Object> requestBody(List<String> texts) {
        List<Map<String, Object>> requests = new ArrayList<>(texts.size());
        for (String text : texts) {
            Map<String, Object> request = new LinkedHashMap<>();
            request.put("model", "models/" + model);
            request.put("content", Map.of("parts", List.of(Map.of("text", text))));
            request.put("outputDimensionality", dimensions);
            requests.add(request);
        }
        return Map.of("requests", requests);
    }

    /** Đọc {@code embeddings[i].values}; số vector phải khớp số văn bản. */
    List<float[]> parse(String body, int expected) {
        JsonNode root;
        try {
            root = objectMapper.readTree(body == null ? "" : body);
        } catch (JacksonException e) {
            throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Phản hồi embedding không phải JSON", e);
        }
        JsonNode embeddings = root.path("embeddings");
        if (!embeddings.isArray() || embeddings.size() != expected) {
            throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE,
                    "Phản hồi embedding thiếu vector (cần " + expected + ")");
        }
        List<float[]> out = new ArrayList<>(expected);
        for (JsonNode embedding : embeddings) {
            JsonNode values = embedding.path("values");
            if (!values.isArray() || values.isEmpty()) {
                throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Vector embedding rỗng");
            }
            float[] vector = new float[values.size()];
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) values.get(i).asDouble();
            }
            out.add(EmbeddingClient.normalize(vector));
        }
        return out;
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
