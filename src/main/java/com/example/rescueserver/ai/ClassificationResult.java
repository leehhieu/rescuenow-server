package com.example.rescueserver.ai;

import java.util.List;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;

/**
 * Kết quả phân loại sự cố — chỉ là <b>gợi ý</b>; người dùng xác nhận / sửa trước khi gửi yêu cầu (human-in-the-loop).
 *
 * @param fallbackReason khác {@code null} khi {@code source = RULE} vì LLM không dùng được
 */
public record ClassificationResult(
        IncidentCategory category,
        Urgency urgency,
        List<ServiceCode> suggestedServices,
        double confidence,
        String explanation,
        AiSource source,
        FallbackReason fallbackReason) {

    public ClassificationResult {
        suggestedServices = List.copyOf(suggestedServices);
    }

    public ClassificationResult withSource(AiSource newSource) {
        return new ClassificationResult(category, urgency, suggestedServices, confidence, explanation, newSource,
                fallbackReason);
    }

    public ClassificationResult withFallbackReason(FallbackReason reason) {
        return new ClassificationResult(category, urgency, suggestedServices, confidence, explanation, source,
                reason);
    }
}
