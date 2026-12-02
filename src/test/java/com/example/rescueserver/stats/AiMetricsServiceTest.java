package com.example.rescueserver.stats;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.ClassificationResult;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;

/**
 * UC-44 trên dữ liệu cố định. 6 lần phân loại:
 * <pre>
 * LLM   0.9  1 000 ms · LLM 0.5 3 000 ms · RULE(TIMEOUT) 0.9 5 000 ms × 2 · RULE(LLM_DISABLED) 0.3 10 ms · CACHE 0.9 2 ms
 * </pre>
 * và 4 yêu cầu: 3 có phân loại (AI nói TIRE; người dùng chọn TIRE, ENGINE, TIRE) + 1 yêu cầu seed không có phân loại.
 */
class AiMetricsServiceTest extends IntegrationTestBase {

    private static final Instant T0 = Instant.parse("2026-11-20T02:00:00Z");

    private AiClassificationLog log(User user, AiSource source, FallbackReason reason, double confidence,
                                    int latencyMs) {
        ClassificationResult result = new ClassificationResult(IncidentCategory.TIRE, Urgency.MEDIUM,
                List.of(ServiceCode.TIRE_REPAIR), confidence, "Thủng lốp", source, reason);
        return aiLogRepository.save(new AiClassificationLog(user, "a".repeat(64), VehicleType.MOTORBIKE, result,
                "{}", latencyMs, T0));
    }

    private void request(User user, Company company, AiClassificationLog classification, IncidentCategory chosen) {
        requestRepository.save(new RescueRequest(user, company, classification,
                new RescueRequest.Incident(VehicleType.MOTORBIKE, "Xe máy bị thủng lốp", 21.0, 105.8,
                        "ĐH Bách khoa Hà Nội", chosen, Urgency.MEDIUM, ServiceCode.TIRE_REPAIR),
                new RescueRequest.Quote(1.0, 50_000, 8), T0));
    }

    @Test
    void metrics_matchHandCalculation() throws Exception {
        User user = createUser("0911111111", Role.USER);
        Company company = createCompanyAccount("0922222201", CompanyStatus.APPROVED).getCompany();
        AiClassificationLog llm = log(user, AiSource.LLM, null, 0.9, 1000);
        log(user, AiSource.LLM, null, 0.5, 3000);
        AiClassificationLog timeout = log(user, AiSource.RULE, FallbackReason.TIMEOUT, 0.9, 5000);
        log(user, AiSource.RULE, FallbackReason.TIMEOUT, 0.9, 5000);
        log(user, AiSource.RULE, FallbackReason.LLM_DISABLED, 0.3, 10);
        AiClassificationLog cache = log(user, AiSource.CACHE, null, 0.9, 2);
        request(user, company, llm, IncidentCategory.TIRE);
        request(user, company, timeout, IncidentCategory.ENGINE);   // người dùng sửa gợi ý AI
        request(user, company, cache, IncidentCategory.TIRE);
        request(user, company, null, IncidentCategory.OTHER);       // dữ liệu seed: không tính

        call(get("/api/admin/ai-metrics"), tokenFor(createUser("0900000001", Role.ADMIN)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClassifications").value(6))
                .andExpect(jsonPath("$.bySource.LLM").value(2))
                .andExpect(jsonPath("$.bySource.RULE").value(3))
                .andExpect(jsonPath("$.bySource.CACHE").value(1))
                .andExpect(jsonPath("$.fallbackRate").value(0.5))              // 3 RULE / 6
                .andExpect(jsonPath("$.fallbackReasons.TIMEOUT").value(2))
                .andExpect(jsonPath("$.fallbackReasons.LLM_DISABLED").value(1))
                .andExpect(jsonPath("$.fallbackReasons.HTTP_ERROR").doesNotExist())
                .andExpect(jsonPath("$.avgLatencyMs").value(2335))             // 14 012 / 6 = 2 335,3
                .andExpect(jsonPath("$.p95LatencyMs").value(5000))             // hạng ceil(0,95 × 6) = 6
                .andExpect(jsonPath("$.lowConfidenceRate").value(0.333))       // 0,5 và 0,3 < 0,6 → 2 / 6
                .andExpect(jsonPath("$.requestsWithAi").value(3))
                .andExpect(jsonPath("$.correctionRate").value(0.333));         // 1 / 3, bỏ yêu cầu seed
    }

    @Test
    void noData_returnsZeroCountsAndNullRates() throws Exception {
        call(get("/api/admin/ai-metrics"), tokenFor(createUser("0900000001", Role.ADMIN)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClassifications").value(0))
                .andExpect(jsonPath("$.bySource.LLM").value(0))
                .andExpect(jsonPath("$.fallbackRate").doesNotExist())
                .andExpect(jsonPath("$.p95LatencyMs").doesNotExist())
                .andExpect(jsonPath("$.correctionRate").doesNotExist());
    }
}
