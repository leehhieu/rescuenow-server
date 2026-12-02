package com.example.rescueserver.stats.dto;

import java.util.Map;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;

/**
 * Chỉ số vận hành của bộ phân loại AI (UC-44, Plan/02-api.md mục 5.5) — đo trên dữ liệu thật của hệ thống, bổ sung cho
 * độ chính xác đo offline ở {@code ai-eval/report.md}. Tỉ lệ / độ trễ là {@code null} khi chưa có dữ liệu.
 */
public record AiMetricsDto(
        long totalClassifications,
        Map<AiSource, Long> bySource,
        Double fallbackRate,
        Map<FallbackReason, Long> fallbackReasons,
        Long avgLatencyMs,
        Long p95LatencyMs,
        Double lowConfidenceRate,
        long requestsWithAi,
        Double correctionRate) {
}
