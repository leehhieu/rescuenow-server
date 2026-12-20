package com.example.rescueserver.assistant;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình trợ lý AI ({@code app.assistant.*}). Khoá API, địa chỉ, timeout dùng chung {@code app.ai.*}.
 *
 * @param embeddingModel      model embedding Gemini (mặc định {@code gemini-embedding-2})
 * @param embeddingDimensions số chiều vector (128–3072)
 * @param topK                số đoạn hướng dẫn tối đa đưa vào prompt
 * @param minSimilarity       cosine tối thiểu để coi một đoạn là liên quan
 * @param maxCompanies        số thẻ công ty tối đa trong một lời đáp
 * @param indexRetryAfter     dựng chỉ mục embedding lỗi thì chờ bao lâu mới thử lại (trong lúc đó dùng từ khoá)
 */
@ConfigurationProperties("app.assistant")
public record AssistantProperties(
        String embeddingModel,
        Integer embeddingDimensions,
        Integer topK,
        Double minSimilarity,
        Integer maxCompanies,
        Duration indexRetryAfter) {

    public AssistantProperties {
        embeddingModel = embeddingModel == null || embeddingModel.isBlank() ? "gemini-embedding-2" : embeddingModel.trim();
        embeddingDimensions = embeddingDimensions == null ? 768 : embeddingDimensions;
        topK = topK == null ? 3 : topK;
        minSimilarity = minSimilarity == null ? 0.5 : minSimilarity;
        maxCompanies = maxCompanies == null ? 3 : maxCompanies;
        indexRetryAfter = indexRetryAfter == null ? Duration.ofMinutes(1) : indexRetryAfter;
    }
}
