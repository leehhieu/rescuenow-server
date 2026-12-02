package com.example.rescueserver.ai.dto;

import java.util.List;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;

/**
 * Kết quả phân tích trả cho app (Plan/02-api.md 5.3). {@code lowConfidence = confidence < ngưỡng} → app bắt người
 * dùng tự chọn loại sự cố (BR-10).
 */
public record ClassificationDto(
        Long classificationId,
        IncidentCategory category,
        Urgency urgency,
        List<ServiceCode> suggestedServices,
        double confidence,
        boolean lowConfidence,
        String explanation,
        AiSource source) {
}
