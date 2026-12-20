package com.example.rescueserver.request;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.springframework.test.web.servlet.ResultActions;

/**
 * Dữ liệu dựng sẵn cho test yêu cầu cứu hộ: công ty ở toạ độ (21.0050, 105.8430) — trùng điểm sự cố "ĐH Bách khoa" →
 * khoảng cách 0 km, giá = giá cơ bản 45 000, ETA 5 phút. Phân loại và tạo yêu cầu đi qua API thật.
 */
public abstract class RequestTestBase extends IntegrationTestBase {

    public record CompanyFixture(User account, String token, Company company, RescueVehicle vehicle) {
    }

    public record UserFixture(User user, String token) {
    }

    protected UserFixture user(String phone) {
        User user = createUser(phone, Role.USER);
        return new UserFixture(user, tokenFor(user));
    }

    /** Công ty đã duyệt, bán vá lốp xe máy 45 000 + 5 000/km, có một xe {@code AVAILABLE}. */
    protected CompanyFixture company(String phone) {
        return company(phone, CompanyStatus.APPROVED);
    }

    protected CompanyFixture company(String phone, CompanyStatus status) {
        User account = createCompanyAccount(phone, status);
        Company company = account.getCompany();
        serviceRepository.save(new OfferedService(company, ServiceCode.TIRE_REPAIR, VehicleType.MOTORBIKE,
                45_000, 5_000, true));
        RescueVehicle vehicle = addVehicle(company, RescueVehicleStatus.AVAILABLE);
        return new CompanyFixture(account, tokenFor(account), company, vehicle);
    }

    private int plateCounter;

    protected RescueVehicle addVehicle(Company company, RescueVehicleStatus status) {
        plateCounter++;
        String plate = "29C-%03d.%02d".formatted(company.getId() % 1000, plateCounter % 100);
        return vehicleRepository.save(new RescueVehicle(company, plate, RescueVehicleKind.SERVICE_VAN, null, status));
    }

    /** Gọi bước phân tích (AI — trong test là luật từ khoá), trả {@code classificationId}. */
    /**
     * Một lượt chat với trợ lý AI (UC-17) → {@code classificationId} để form tham chiếu. Profile test không có
     * {@code AI_API_KEY} nên trợ lý trả lời ở chế độ cơ bản (luật từ khoá: TIRE / MEDIUM).
     */
    protected long classify(String userToken) throws Exception {
        String body = call(post("/api/assistant/chat"), userToken, """
                {"messages": [{"role": "USER", "text": "Xe máy bị thủng lốp trước cổng trường"}],
                 "vehicleType": "MOTORBIKE", "lat": 21.0050, "lng": 105.8430}
                """)
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"classificationId\"\\s*:\\s*(\\d+).*", "$1"));
    }

    protected static String createBody(long classificationId, long companyId) {
        return createBody(classificationId, companyId, "TIRE", "MEDIUM");
    }

    protected static String createBody(long classificationId, long companyId, String category, String urgency) {
        return """
                {"classificationId": %d, "vehicleType": "MOTORBIKE",
                 "description": "  Xe máy bị thủng lốp trước cổng trường  ",
                 "lat": 21.0050, "lng": 105.8430, "addressText": "ĐH Bách khoa Hà Nội, Q. Hai Bà Trưng",
                 "category": "%s", "urgency": "%s", "serviceCode": "TIRE_REPAIR", "companyId": %d}
                """.formatted(classificationId, category, urgency, companyId);
    }

    protected ResultActions postCreate(String userToken, long companyId) throws Exception {
        return call(post("/api/requests"), userToken, createBody(classify(userToken), companyId));
    }

    /** Tạo yêu cầu PENDING qua API, trả id. */
    protected long createRequest(UserFixture user, CompanyFixture company) throws Exception {
        String body = postCreate(user.token(), company.company().getId())
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceFirst("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    protected static String acceptBody(long vehicleId, Integer eta) {
        return "{\"vehicleId\": %d, \"staffName\": \"  Trần Văn Bình \", \"etaMinutes\": %s}"
                .formatted(vehicleId, eta == null ? "null" : eta.toString());
    }

    protected RequestStatus statusOf(long requestId) {
        return requestRepository.findById(requestId).orElseThrow().getStatus();
    }
}
