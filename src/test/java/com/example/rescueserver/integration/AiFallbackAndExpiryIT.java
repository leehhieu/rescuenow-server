package com.example.rescueserver.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.integration.ApiTestClient.Response;
import com.example.rescueserver.request.RequestExpiryService;
import com.example.rescueserver.user.Role;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Luồng tích hợp 2 (D4): chế độ suy giảm + hết hạn — LLM hết giờ khi chat với trợ lý → vẫn phân loại bằng luật (NFR-05) →
 * người dùng sửa gợi ý rồi gửi (human-in-the-loop, BR-10) → không công ty nào nhận, đồng hồ tua quá thời gian chờ →
 * job chuyển EXPIRED (BR-06) → người dùng gửi lại được (BR-04) trong lúc LLM trả kết quả hỏng → chỉ số AI phản ánh.
 */
class AiFallbackAndExpiryIT extends IntegrationFlowBase {

    private static final String FIRST = "Ô tô của tôi đề không nổ, chỉ nghe tạch tạch, đèn táp lô tối dần";
    private static final String SECOND = "Ô tô vẫn đề không nổ được, đã chờ mãi chưa có ai tới giúp";

    @Autowired
    private RequestExpiryService expiryService;

    /** Công ty đã duyệt ở đúng vị trí sự cố, có dịch vụ kích bình ô tô và một xe sẵn sàng. */
    private long companyAt(String phone) {
        Company company = createCompanyAccount(phone, CompanyStatus.APPROVED).getCompany();
        serviceRepository.save(new OfferedService(company, ServiceCode.JUMP_START, VehicleType.CAR, 200_000, 10_000,
                true));
        vehicleRepository.save(new RescueVehicle(company, "29C-777.77", RescueVehicleKind.SERVICE_VAN, null,
                RescueVehicleStatus.AVAILABLE));
        return company.getId();
    }

    /** Một lượt chat với trợ lý (đường AI duy nhất sau P16) — mô tả là tin nhắn đầu. */
    private Response classify(String token, String description) {
        return api.post("/api/assistant/chat", token, """
                {"messages": [{"role": "USER", "text": "%s"}], "vehicleType": "CAR", "lat": 21.0050, "lng": 105.8430}
                """.formatted(description)).expect(200);
    }

    private Response create(String token, long classificationId, String description, String category,
                            long companyId) {
        return api.post("/api/requests", token, """
                {"classificationId": %d, "vehicleType": "CAR", "description": "%s",
                 "lat": 21.0050, "lng": 105.8430, "addressText": "ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng",
                 "category": "%s", "urgency": "MEDIUM", "serviceCode": "JUMP_START", "companyId": %d}
                """.formatted(classificationId, description, category, companyId));
    }

    @Test
    void llmTimeout_fallsBackToRules_userCorrects_requestExpires_userResends() {
        long companyId = companyAt("0922222201");
        String admin = api.login(createUser("0900000001", Role.ADMIN).getPhone(), PASSWORD);
        api.registerUser("Trần Thị Bình", "0911111112", FLOW_PASSWORD);
        String user = api.login("0911111112", FLOW_PASSWORD);

        // 1. LLM hết giờ → vẫn 200, nguồn RULE; nhật ký ghi lý do TIMEOUT
        fakeLlm.timeout();
        Response first = classify(user, FIRST);
        assertThat((String) first.json("$.source")).isEqualTo("RULE");
        long firstId = first.longAt("$.classificationId");
        AiClassificationLog log = aiLogRepository.findById(firstId).orElseThrow();
        assertThat(log.getFallbackReason()).isEqualTo(FallbackReason.TIMEOUT);

        // 2. Người dùng sửa loại sự cố khác gợi ý của AI rồi gửi
        String aiCategory = first.json("$.suggestion.category");
        String corrected = "BATTERY".equals(aiCategory) ? "ENGINE" : "BATTERY";
        long requestId = create(user, firstId, FIRST, corrected, companyId).expect(201).id();
        Response created = api.get("/api/requests/" + requestId, user).expect(200);
        assertThat((String) created.json("$.category")).isEqualTo(corrected);
        assertThat((String) created.json("$.ai.category")).isEqualTo(aiCategory);
        // BR-04: đang có yêu cầu mở thì không gửi thêm được
        assertThat(create(user, firstId, FIRST, corrected, companyId).status()).isEqualTo(422);

        // 3. Chưa quá 5 phút → job không đụng tới; quá 5 phút → EXPIRED, lịch sử do hệ thống ghi
        mutableClock.advance(Duration.ofMinutes(4));
        assertThat(expiryService.expireOverdue(mutableClock.instant())).isZero();
        mutableClock.advance(Duration.ofMinutes(1).plusSeconds(1));
        assertThat(expiryService.expireOverdue(mutableClock.instant())).isEqualTo(1);
        Response expired = api.get("/api/requests/" + requestId, user).expect(200);
        assertThat((String) expired.json("$.status")).isEqualTo("EXPIRED");
        assertThat((List<String>) expired.json("$.timeline[*].actorRole")).containsExactly("USER", "SYSTEM");
        assertThat((String) expired.json("$.timeline[1].note")).isEqualTo("Quá thời gian chờ");
        assertThat((Boolean) expired.json("$.canCancel")).isFalse();
        assertThat(api.get("/api/requests/me/active", user).status()).isEqualTo(204);

        // 4. Gửi lại: LLM lần này trả nội dung không phải JSON → vẫn RULE; BR-04 đã được giải phóng → 201
        fakeLlm.invalidJson();
        Response second = classify(user, SECOND);
        assertThat((String) second.json("$.source")).isEqualTo("RULE");
        create(user, second.longAt("$.classificationId"), SECOND, second.json("$.suggestion.category"), companyId)
                .expect(201);
        assertThat(fakeLlm.calls()).isEqualTo(2);

        // 5. Chỉ số AI: mọi lần phân loại đều fallback, đếm đúng từng lý do; có ít nhất một lần người dùng sửa
        Response metrics = api.get("/api/admin/ai-metrics", admin).expect(200);
        assertThat(metrics.longAt("$.totalClassifications")).isEqualTo(2);
        assertThat(metrics.doubleAt("$.fallbackRate")).isEqualTo(1.0);
        assertThat(metrics.longAt("$.fallbackReasons.TIMEOUT")).isEqualTo(1);
        assertThat(metrics.longAt("$.fallbackReasons.INVALID_RESPONSE")).isEqualTo(1);
        assertThat(metrics.longAt("$.requestsWithAi")).isEqualTo(2);
        assertThat(metrics.doubleAt("$.correctionRate")).isEqualTo(0.5);   // 1 trong 2 yêu cầu sửa gợi ý
        // P16: cả hai lần phân loại là lượt chat, cả hai dẫn tới yêu cầu; dịch vụ JUMP_START được giữ nguyên
        assertThat(metrics.longAt("$.chatTurns")).isEqualTo(2);
        assertThat(metrics.longAt("$.requestsFromChat")).isEqualTo(2);
        assertThat(metrics.doubleAt("$.chatToRequestRate")).isEqualTo(1.0);

        Response adminStats = api.get("/api/admin/stats", admin).expect(200);
        assertThat(adminStats.longAt("$.requestsByStatus.EXPIRED")).isEqualTo(1);
        assertThat(adminStats.longAt("$.requestsByStatus.PENDING")).isEqualTo(1);
        assertThat(adminStats.doubleAt("$.expiredRate")).isEqualTo(1.0);   // 1 hết hạn / (0 được nhận + 1)
    }
}
