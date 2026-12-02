package com.example.rescueserver.ai;

import java.time.Duration;
import java.util.Locale;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình AI ({@code app.ai.*}, đọc từ {@code rescueserver/.env}). Không có {@code apiKey} → chế độ suy giảm (chỉ
 * dùng luật). Có key mà thiếu {@code model} → dừng khởi động với thông báo rõ, tránh chạy âm thầm bằng luật.
 *
 * @param thinkingLevel tuỳ chọn, gửi {@code thinkingConfig.thinkingLevel} cho Gemini (vd {@code MINIMAL}); trống = không gửi
 */
@ConfigurationProperties("app.ai")
public record AiProperties(
        String provider,
        String apiKey,
        String model,
        String baseUrl,
        String thinkingLevel,
        Duration timeout,
        Duration connectTimeout,
        Duration cacheTtl,
        Long cacheMaxSize,
        Double lowConfidenceThreshold) {

    public static final String GEMINI = "gemini";

    public AiProperties {
        provider = provider == null || provider.isBlank() ? GEMINI : provider.trim().toLowerCase(Locale.ROOT);
        apiKey = apiKey == null ? "" : apiKey.trim();
        model = model == null ? "" : model.trim();
        baseUrl = baseUrl == null || baseUrl.isBlank() ? "https://generativelanguage.googleapis.com" : baseUrl.trim();
        timeout = timeout == null ? Duration.ofSeconds(5) : timeout;
        connectTimeout = connectTimeout == null ? Duration.ofSeconds(2) : connectTimeout;
        cacheTtl = cacheTtl == null ? Duration.ofHours(24) : cacheTtl;
        cacheMaxSize = cacheMaxSize == null ? 10_000L : cacheMaxSize;
        lowConfidenceThreshold = lowConfidenceThreshold == null ? 0.6 : lowConfidenceThreshold;
        if (!apiKey.isEmpty()) {
            if (model.isEmpty()) {
                throw new IllegalStateException(
                        "Đã có AI_API_KEY nhưng thiếu AI_MODEL trong rescueserver/.env (vd gemini-3.5-flash-lite)");
            }
            if (!GEMINI.equals(provider)) {
                throw new IllegalStateException("AI_PROVIDER chưa hỗ trợ: " + provider + " (chỉ có: gemini)");
            }
        }
    }

    public boolean llmEnabled() {
        return !apiKey.isEmpty();
    }
}
