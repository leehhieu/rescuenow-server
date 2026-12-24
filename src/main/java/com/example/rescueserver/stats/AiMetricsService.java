package com.example.rescueserver.stats;

import java.util.List;
import java.util.Map;

import com.example.rescueserver.ai.AiProperties;
import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.stats.dto.AiMetricsDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Chỉ số AI cho admin (UC-44), tính từ {@code ai_classification_logs} và {@code rescue_requests}:
 * <ul>
 *   <li>{@code fallbackRate} = số lần phải dùng luật vì LLM không dùng được (có {@code fallbackReason}) / tổng số lần phân loại;</li>
 *   <li>{@code lowConfidenceRate} = tỉ lệ {@code confidence < app.ai.low-confidence-threshold} (người dùng buộc tự chọn);</li>
 *   <li>{@code p95LatencyMs} theo phương pháp nearest-rank ({@link StatsMath#p95});</li>
 *   <li>{@code correctionRate} = yêu cầu có loại sự cố khác gợi ý AI / yêu cầu có phân loại — yêu cầu seed lịch sử
 *       và yêu cầu tự điền không qua trợ lý ({@code classification_id = NULL}) không tính;</li>
 *   <li>{@code chatToRequestRate} = yêu cầu tạo từ thẻ công ty của trợ lý / số lượt chat;</li>
 *   <li>{@code serviceKeptRate} = yêu cầu giữ nguyên dịch vụ AI gợi ý / yêu cầu có phân loại;</li>
 *   <li>{@code offline*} = kết quả đánh giá offline ({@link AiEvalProperties}).</li>
 * </ul>
 */
@Service
public class AiMetricsService {

    private final StatsQueries queries;
    private final AiProperties aiProperties;
    private final AiEvalProperties evalProperties;
    private final ObjectMapper objectMapper;

    public AiMetricsService(StatsQueries queries, AiProperties aiProperties, AiEvalProperties evalProperties,
                            ObjectMapper objectMapper) {
        this.queries = queries;
        this.aiProperties = aiProperties;
        this.evalProperties = evalProperties;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public AiMetricsDto metrics() {
        long total = queries.classificationCount();
        Map<AiSource, Long> bySource = queries.classificationsBySource();
        Map<FallbackReason, Long> fallbackReasons = queries.fallbackReasons();
        long fallbacks = fallbackReasons.values().stream().mapToLong(Long::longValue).sum();
        List<Integer> latencies = queries.latenciesMs();
        long withAi = queries.requestsWithAi();
        long chatTurns = queries.chatTurns();
        long fromChat = queries.requestsFromChat();
        return new AiMetricsDto(
                total,
                bySource,
                StatsMath.ratio(fallbacks, total),
                fallbackReasons,
                StatsMath.averageLong(latencies),
                StatsMath.p95(latencies),
                StatsMath.ratio(queries.lowConfidenceCount(aiProperties.lowConfidenceThreshold()), total),
                withAi,
                StatsMath.ratio(queries.correctedRequests(), withAi),
                chatTurns,
                fromChat,
                StatsMath.ratio(fromChat, chatTurns),
                StatsMath.ratio(keptService(), withAi),
                evalProperties.categoryAccuracy(),
                evalProperties.criticalRecall(),
                evalProperties.note() == null || evalProperties.note().isBlank() ? null : evalProperties.note());
    }

    /**
     * Số yêu cầu gửi đúng dịch vụ AI gợi ý: lượt chat lưu {@code serviceCode}, phân loại ở form cũ lưu
     * {@code suggestedServices} (lấy phần tử đầu).
     */
    private long keptService() {
        long kept = 0;
        for (Object[] row : queries.chosenServiceAndAiResult()) {
            String suggested = suggestedService((String) row[1]);
            if (suggested != null && suggested.equals(((ServiceCode) row[0]).name())) {
                kept++;
            }
        }
        return kept;
    }

    private String suggestedService(String resultJson) {
        try {
            JsonNode root = objectMapper.readTree(resultJson);
            JsonNode service = root.path("serviceCode");
            if (service.isString()) {
                return service.stringValue();
            }
            JsonNode first = root.path("suggestedServices").path(0);
            return first.isString() ? first.stringValue() : null;
        } catch (JacksonException e) {
            return null;
        }
    }
}
