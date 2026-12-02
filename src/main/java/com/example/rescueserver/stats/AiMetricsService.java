package com.example.rescueserver.stats;

import java.util.List;
import java.util.Map;

import com.example.rescueserver.ai.AiProperties;
import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.stats.dto.AiMetricsDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Chỉ số AI cho admin (UC-44), tính từ {@code ai_classification_logs} và {@code rescue_requests}:
 * <ul>
 *   <li>{@code fallbackRate} = số lần phân loại bằng luật (RULE) / tổng số lần phân loại;</li>
 *   <li>{@code lowConfidenceRate} = tỉ lệ {@code confidence < app.ai.low-confidence-threshold} (người dùng buộc tự chọn);</li>
 *   <li>{@code p95LatencyMs} theo phương pháp nearest-rank ({@link StatsMath#p95});</li>
 *   <li>{@code correctionRate} = yêu cầu có loại sự cố khác gợi ý AI / yêu cầu có phân loại — yêu cầu seed lịch sử
 *       ({@code classification_id = NULL}) không tính.</li>
 * </ul>
 */
@Service
public class AiMetricsService {

    private final StatsQueries queries;
    private final AiProperties aiProperties;

    public AiMetricsService(StatsQueries queries, AiProperties aiProperties) {
        this.queries = queries;
        this.aiProperties = aiProperties;
    }

    @Transactional(readOnly = true)
    public AiMetricsDto metrics() {
        long total = queries.classificationCount();
        Map<AiSource, Long> bySource = queries.classificationsBySource();
        List<Integer> latencies = queries.latenciesMs();
        long withAi = queries.requestsWithAi();
        return new AiMetricsDto(
                total,
                bySource,
                StatsMath.ratio(bySource.get(AiSource.RULE), total),
                queries.fallbackReasons(),
                StatsMath.averageLong(latencies),
                StatsMath.p95(latencies),
                StatsMath.ratio(queries.lowConfidenceCount(aiProperties.lowConfidenceThreshold()), total),
                withAi,
                StatsMath.ratio(queries.correctedRequests(), withAi));
    }
}
