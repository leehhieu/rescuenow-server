package com.example.rescueserver.ai;

import java.time.Duration;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

/**
 * Decorator cache (Caffeine): khoá = SHA-256(mô tả chuẩn hoá | loại xe) nên khác hoa/thường, dấu câu, khoảng trắng
 * vẫn trúng. <b>Chỉ cache kết quả {@code LLM}</b> — không giữ kết quả luật cả ngày khi LLM đã hồi phục. Trúng cache
 * trả bản sao {@code source = CACHE} (tiết kiệm hạn mức và độ trễ).
 */
public class CachingIncidentClassifier implements IncidentClassifier {

    private final IncidentClassifier delegate;
    private final Cache<String, ClassificationResult> cache;

    public CachingIncidentClassifier(IncidentClassifier delegate, Duration ttl, long maxSize) {
        this.delegate = delegate;
        this.cache = Caffeine.newBuilder().expireAfterWrite(ttl).maximumSize(maxSize).build();
    }

    @Override
    public ClassificationResult classify(ClassificationInput input) {
        String key = TextNormalizer.inputHash(input.description(), input.vehicleType());
        ClassificationResult cached = cache.getIfPresent(key);
        if (cached != null) {
            return cached.withSource(AiSource.CACHE);
        }
        ClassificationResult result = delegate.classify(input);
        if (result.source() == AiSource.LLM) {
            cache.put(key, result);
        }
        return result;
    }
}
