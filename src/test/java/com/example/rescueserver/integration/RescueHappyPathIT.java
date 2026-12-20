package com.example.rescueserver.integration;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import com.example.rescueserver.integration.ApiTestClient.Response;
import com.example.rescueserver.user.Role;

import org.junit.jupiter.api.Test;

/**
 * Luồng tích hợp 1 (D4): quy trình 4.1 "Gửi yêu cầu cứu hộ" + 4.2 "Tiếp nhận & xử lý" trọn vẹn, mọi bước qua HTTP như
 * app thật — đăng ký công ty → admin duyệt → công ty khai dịch vụ + xe → người dùng đăng ký → AI phân loại (LLM giả)
 * → tìm công ty → gửi yêu cầu → công ty nhận / bắt đầu / hoàn tất → người dùng đánh giá → thống kê và chỉ số AI.
 *
 * <p>Công ty đặt ở (21.0200, 105.8430), sự cố ở ĐH Bách khoa (21.0050, 105.8430) → 1,7 km;
 * giá = 50 000 + 5 000 × 1,7 = 58 500 → 59 000 đ (BR-11); ETA = ceil(5 + 1,7 / 25 × 60) = ceil(9,08) = 10 phút.
 */
class RescueHappyPathIT extends IntegrationFlowBase {

    private static final String DESCRIPTION = "Xe máy của tôi bị cán đinh, lốp sau xẹp hẳn trước cổng trường";

    @Test
    void sendRequest_companyHandlesIt_userReviews_statsReflectIt() {
        // 1. Admin (tạo bằng repository, BCrypt); công ty đăng ký qua API → PENDING → admin duyệt qua API
        String admin = api.login(createUser("0900000001", Role.ADMIN).getPhone(), PASSWORD);
        Response registered = api.post("/api/companies/register", null, """
                {"account": {"fullName": "Đỗ Văn Hùng", "phone": "0922222209", "email": null, "password": "%s"},
                 "company": {"name": "Cứu hộ Bách Khoa", "licenseNo": "0101000009", "address": "1 Đại Cồ Việt, Hà Nội",
                             "phone": "0981000009", "lat": 21.0200, "lng": 105.8430, "serviceRadiusKm": 10}}
                """.formatted(FLOW_PASSWORD)).expect(201);
        assertThat((String) registered.json("$.companyStatus")).isEqualTo("PENDING");
        long companyId = registered.longAt("$.companyId");
        api.post("/api/admin/companies/" + companyId + "/approve", admin, null).expect(200);

        // 2. Công ty đăng nhập, thêm dịch vụ vá lốp xe máy và một xe sẵn sàng
        String company = api.login("0922222209", FLOW_PASSWORD);
        api.post("/api/company/services", company, """
                {"serviceCode": "TIRE_REPAIR", "vehicleType": "MOTORBIKE", "basePrice": 50000, "pricePerKm": 5000,
                 "active": true}
                """).expect(201);
        long vehicleId = api.post("/api/company/vehicles", company, """
                {"plateNo": "29C-999.99", "vehicleKind": "SERVICE_VAN", "equipment": "Bộ vá lốp", "status": "AVAILABLE"}
                """).expect(201).id();

        // 3. Người dùng đăng ký, đăng nhập; chat với trợ lý AI, LLM (giả) phân loại → TIRE / MEDIUM / 0.9 + thẻ công ty
        api.registerUser("Nguyễn Văn An", "0911111111", FLOW_PASSWORD);
        String user = api.login("0911111111", FLOW_PASSWORD);
        fakeLlm.respondWith(FakeLlmClient.chat("1. Dắt xe vào lề.", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9,
                true, "tire-flat-motorbike"));
        Response classified = api.post("/api/assistant/chat", user, """
                {"messages": [{"role": "USER", "text": "%s"}], "vehicleType": "MOTORBIKE",
                 "lat": 21.0050, "lng": 105.8430}
                """.formatted(DESCRIPTION)).expect(200);
        assertThat((String) classified.json("$.source")).isEqualTo("LLM");
        assertThat((String) classified.json("$.suggestion.category")).isEqualTo("TIRE");
        assertThat((Boolean) classified.json("$.suggestion.lowConfidence")).isFalse();
        assertThat(classified.longAt("$.companies[0].companyId")).isEqualTo(companyId);
        assertThat(fakeLlm.calls()).isEqualTo(1);
        long classificationId = classified.longAt("$.classificationId");

        // 4. Tìm công ty tại Bách khoa → có công ty vừa duyệt, giá và ETA đúng công thức
        Response matches = api.post("/api/matching/search", user, """
                {"serviceCode": "TIRE_REPAIR", "vehicleType": "MOTORBIKE", "lat": 21.0050, "lng": 105.8430}
                """).expect(200);
        assertThat((List<Object>) matches.json("$")).hasSize(1);
        assertThat(matches.longAt("$[0].companyId")).isEqualTo(companyId);
        assertThat(matches.doubleAt("$[0].distanceKm")).isEqualTo(1.7);
        assertThat(matches.longAt("$[0].estimatedPrice")).isEqualTo(59_000);
        assertThat(matches.longAt("$[0].etaMinutes")).isEqualTo(10);

        // 5. Gửi yêu cầu → PENDING; công ty thấy trong nhóm chờ, chưa thấy thông tin khách
        long requestId = api.post("/api/requests", user, """
                {"classificationId": %d, "vehicleType": "MOTORBIKE", "description": "%s",
                 "lat": 21.0050, "lng": 105.8430, "addressText": "ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng",
                 "category": "TIRE", "urgency": "MEDIUM", "serviceCode": "TIRE_REPAIR", "companyId": %d}
                """.formatted(classificationId, DESCRIPTION, companyId)).expect(201).id();
        assertThat((String) api.get("/api/requests/" + requestId, user).json("$.status")).isEqualTo("PENDING");
        assertThat((List<Integer>) api.get("/api/company/requests?group=PENDING", company).json("$[*].id"))
                .containsExactly((int) requestId);
        Response pendingDetail = api.get("/api/company/requests/" + requestId, company).expect(200);
        assertThat((Object) pendingDetail.json("$.customer")).isNull();

        // 6. Công ty nhận sau 7 phút (chọn xe, nhân viên) → ACCEPTED, xe BUSY; hai bên thấy SĐT của nhau
        mutableClock.advance(Duration.ofMinutes(7));
        Response accepted = api.post("/api/company/requests/" + requestId + "/accept", company, """
                {"vehicleId": %d, "staffName": "Trần Văn Bình"}
                """.formatted(vehicleId)).expect(200);
        assertThat((String) accepted.json("$.status")).isEqualTo("ACCEPTED");
        assertThat((String) accepted.json("$.customer.phone")).isEqualTo("0911111111");
        assertThat((String) api.get("/api/company/vehicles", company).json("$[0].status")).isEqualTo("BUSY");
        Response userView = api.get("/api/requests/" + requestId, user).expect(200);
        assertThat((String) userView.json("$.assignment.vehiclePlate")).isEqualTo("29C-999.99");
        assertThat((String) userView.json("$.assignment.staffName")).isEqualTo("Trần Văn Bình");
        assertThat((String) userView.json("$.company.phone")).isEqualTo("0981000009");
        assertThat((Boolean) userView.json("$.canCancel")).isFalse();

        // 7. Đến nơi → IN_PROGRESS; hoàn tất với giá cuối → COMPLETED, xe AVAILABLE
        mutableClock.advance(Duration.ofMinutes(10));
        api.post("/api/company/requests/" + requestId + "/start", company, null).expect(200);
        mutableClock.advance(Duration.ofMinutes(25));
        Response completed = api.post("/api/company/requests/" + requestId + "/complete", company, """
                {"finalPrice": 65000, "note": "Vá 2 lỗ đinh"}
                """).expect(200);
        assertThat((String) completed.json("$.status")).isEqualTo("COMPLETED");
        assertThat((String) api.get("/api/company/vehicles", company).json("$[0].status")).isEqualTo("AVAILABLE");

        // 8. Người dùng đánh giá 5 sao → điểm công ty 5.0 / 1 lượt
        api.post("/api/requests/" + requestId + "/review", user, """
                {"rating": 5, "comment": "Đến nhanh, vá cẩn thận"}
                """).expect(201);
        Response profile = api.get("/api/company/profile", company).expect(200);
        assertThat(profile.doubleAt("$.ratingAvg")).isEqualTo(5.0);
        assertThat(profile.longAt("$.ratingCount")).isEqualTo(1);

        // 9. Dòng thời gian đủ 4 mốc theo thứ tự; thống kê và chỉ số AI phản ánh đúng
        Response finalView = api.get("/api/requests/" + requestId, user).expect(200);
        assertThat((List<String>) finalView.json("$.timeline[*].toStatus"))
                .containsExactly("PENDING", "ACCEPTED", "IN_PROGRESS", "COMPLETED");
        assertThat((List<String>) finalView.json("$.timeline[*].actorRole"))
                .containsExactly("USER", "COMPANY", "COMPANY", "COMPANY");
        assertThat((Boolean) finalView.json("$.canReview")).isFalse();
        assertThat(finalView.longAt("$.review.rating")).isEqualTo(5);

        Response companyStats = api.get("/api/company/stats", company).expect(200);
        assertThat(companyStats.longAt("$.revenue")).isEqualTo(65_000);
        assertThat(companyStats.doubleAt("$.acceptanceRate")).isEqualTo(1.0);
        assertThat(companyStats.doubleAt("$.avgResponseMinutes")).isEqualTo(7.0);

        Response aiMetrics = api.get("/api/admin/ai-metrics", admin).expect(200);
        assertThat((Map<String, Object>) aiMetrics.json("$.bySource")).containsEntry("LLM", 1);
        assertThat(aiMetrics.doubleAt("$.correctionRate")).isEqualTo(0.0);
        assertThat(aiMetrics.doubleAt("$.fallbackRate")).isEqualTo(0.0);
        assertThat(aiMetrics.longAt("$.chatTurns")).isEqualTo(1);
        assertThat(aiMetrics.doubleAt("$.chatToRequestRate")).isEqualTo(1.0);
        assertThat(aiMetrics.doubleAt("$.serviceKeptRate")).isEqualTo(1.0);   // gửi đúng dịch vụ trợ lý gợi ý
        assertThat(aiMetrics.doubleAt("$.offlineCategoryAccuracy")).isEqualTo(0.98);
    }
}
