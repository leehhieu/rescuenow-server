package com.example.rescueserver.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.ai.AiChannel;
import com.example.rescueserver.integration.ApiTestClient.Response;
import com.example.rescueserver.user.Role;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Luồng tích hợp mới của P14 (D4): AI cơ bản của đề nằm ở luồng "chat với trợ lý → thẻ công ty → form điền sẵn →
 * gửi". Mọi bước qua HTTP: công ty đăng ký + được duyệt + khai dịch vụ kéo xe ô tô → người dùng chat 2 lượt (lượt đầu
 * mơ hồ → hỏi thêm; lượt hai đủ thông tin → phân loại ENGINE + thẻ công ty) → gửi yêu cầu kèm {@code classificationId}
 * của lượt chat → công ty nhận, xử lý, hoàn tất → chỉ số AI thấy lượt chat. Lượt thứ ba LLM hết giờ → chế độ cơ bản
 * vẫn trả thẻ công ty (NFR-05).
 */
class AssistantToRequestIT extends IntegrationFlowBase {

    @Test
    void chatWithAssistant_thenSendRequestFromCompanyCard_companyCompletesIt() {
        // 1. Công ty kéo xe ô tô ở gần Bách khoa, được duyệt, có một xe sẵn sàng
        String admin = api.login(createUser("0900000001", Role.ADMIN).getPhone(), PASSWORD);
        long companyId = api.post("/api/companies/register", null, """
                {"account": {"fullName": "Lê Văn Cường", "phone": "0922222208", "email": null, "password": "%s"},
                 "company": {"name": "Cứu hộ Kéo Xe 24h", "licenseNo": "0101000008", "address": "5 Lê Thanh Nghị, Hà Nội",
                             "phone": "0981000008", "lat": 21.0100, "lng": 105.8430, "serviceRadiusKm": 15}}
                """.formatted(FLOW_PASSWORD)).expect(201).longAt("$.companyId");
        api.post("/api/admin/companies/" + companyId + "/approve", admin, null).expect(200);
        String company = api.login("0922222208", FLOW_PASSWORD);
        api.post("/api/company/services", company, """
                {"serviceCode": "TOWING", "vehicleType": "CAR", "basePrice": 300000, "pricePerKm": 20000, "active": true}
                """).expect(201);
        long vehicleId = api.post("/api/company/vehicles", company, """
                {"plateNo": "29C-888.88", "vehicleKind": "TOW_TRUCK", "equipment": "Cẩu kéo", "status": "AVAILABLE"}
                """).expect(201).id();

        api.registerUser("Phạm Thị Dung", "0911111119", FLOW_PASSWORD);
        String user = api.login("0911111119", FLOW_PASSWORD);

        // 2. Lượt 1 mơ hồ → LLM độ tin cậy thấp → hỏi thêm, chưa hiện công ty (BR-10)
        fakeLlm.respondWith(FakeLlmClient.chat("Xe bạn bị sao vậy? Xe còn nổ máy không?", true, "OTHER", "MEDIUM",
                "ONSITE_REPAIR", 0.3, true));
        Response first = api.post("/api/assistant/chat", user, chatBody("""
                [{"role": "USER", "text": "ô tô của tôi bị làm sao ấy"}]""")).expect(200);
        assertThat((List<String>) first.json("$.actions")).containsExactly("ASK_MORE");
        assertThat((List<Object>) first.json("$.companies")).isEmpty();

        // 3. Lượt 2 đủ thông tin → ENGINE / TOWING, thẻ công ty từ CSDL; prompt gửi đủ 3 lượt
        fakeLlm.respondWith(FakeLlmClient.chat("1. Bật đèn khẩn cấp. 2. Ra khỏi xe, đứng sau rào chắn.", true,
                "ENGINE", "HIGH", "TOWING", 0.85, true, "engine-stall"));
        Response second = api.post("/api/assistant/chat", user, chatBody("""
                [{"role": "USER", "text": "ô tô của tôi bị làm sao ấy"},
                 {"role": "ASSISTANT", "text": "Xe bạn bị sao vậy? Xe còn nổ máy không?"},
                 {"role": "USER", "text": "xe chết máy giữa đường, đề mãi không nổ, xe không tự đi được"}]""")).expect(200);
        assertThat(fakeLlm.lastPrompt().turns()).hasSize(3);
        assertThat((String) second.json("$.source")).isEqualTo("LLM");
        assertThat((String) second.json("$.suggestion.category")).isEqualTo("ENGINE");
        assertThat((String) second.json("$.suggestion.serviceCode")).isEqualTo("TOWING");
        assertThat(second.longAt("$.companies[0].companyId")).isEqualTo(companyId);
        long estimated = second.longAt("$.companies[0].estimatedPrice");
        long classificationId = second.longAt("$.classificationId");

        // 4. Bấm "Gửi yêu cầu" trên thẻ → form điền sẵn theo gợi ý → người dùng giữ nguyên, gửi kèm classificationId
        Response created = api.post("/api/requests", user, """
                {"classificationId": %d, "vehicleType": "CAR", "description": "Xe chết máy giữa đường, đề không nổ",
                 "lat": 21.0050, "lng": 105.8430, "addressText": "ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng",
                 "category": "ENGINE", "urgency": "HIGH", "serviceCode": "TOWING", "companyId": %d}
                """.formatted(classificationId, companyId)).expect(201);
        long requestId = created.id();
        assertThat(created.longAt("$.estimatedPrice")).isEqualTo(estimated);
        assertThat((String) created.json("$.ai.category")).isEqualTo("ENGINE");

        // 5. Công ty nhận, bắt đầu, hoàn tất
        mutableClock.advance(Duration.ofMinutes(3));
        api.post("/api/company/requests/" + requestId + "/accept", company, """
                {"vehicleId": %d, "staffName": "Ngô Văn Em"}
                """.formatted(vehicleId)).expect(200);
        api.post("/api/company/requests/" + requestId + "/start", company, null).expect(200);
        assertThat((String) api.post("/api/company/requests/" + requestId + "/complete", company, """
                {"finalPrice": 400000, "note": "Kéo về xưởng"}
                """).expect(200).json("$.status")).isEqualTo("COMPLETED");

        // 6. Log AI: 2 lượt chat, không lưu nguyên văn; yêu cầu tham chiếu đúng lượt thứ hai
        assertThat(aiLogRepository.findAll()).hasSize(2)
                .allSatisfy(log -> {
                    assertThat(log.getChannel()).isEqualTo(AiChannel.CHAT);
                    assertThat(log.getResultJson()).doesNotContain("chết máy");
                });
        assertThat(requestRepository.findById(requestId).orElseThrow().getClassification().getId())
                .isEqualTo(classificationId);

        // 7. LLM hết giờ ở lượt sau → chế độ cơ bản vẫn phân loại bằng luật và trả thẻ công ty
        fakeLlm.timeout();
        Response basic = api.post("/api/assistant/chat", user, chatBody("""
                [{"role": "USER", "text": "ô tô chết máy giữa đường, không nổ máy được, cần kéo xe"}]""")).expect(200);
        assertThat((String) basic.json("$.source")).isEqualTo("RULE");
        assertThat((String) basic.json("$.suggestion.category")).isEqualTo("ENGINE");
    }

    private static String chatBody(String messages) {
        return """
                {"messages": %s, "vehicleType": "CAR", "lat": 21.0050, "lng": 105.8430}
                """.formatted(messages);
    }
}
