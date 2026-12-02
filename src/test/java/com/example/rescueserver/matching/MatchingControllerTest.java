package com.example.rescueserver.matching;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-12: {@code POST /api/matching/search} trên H2 — dữ liệu thật qua repository, lọc và xếp hạng ở strategy. */
class MatchingControllerTest extends IntegrationTestBase {

    private static final String SEARCH = """
            {"serviceCode": "TIRE_REPAIR", "vehicleType": "MOTORBIKE", "lat": 21.0050, "lng": 105.8430}
            """;

    private String userToken;

    @BeforeEach
    void setUp() {
        userToken = tokenFor(createUser("0911111111", Role.USER));
    }

    private Company companyWith(String phone, CompanyStatus status, RescueVehicleStatus vehicleStatus) {
        Company company = createCompanyAccount(phone, status).getCompany();
        serviceRepository.save(new OfferedService(company, ServiceCode.TIRE_REPAIR, VehicleType.MOTORBIKE,
                45_000, 5_000, true));
        vehicleRepository.save(new RescueVehicle(company, "29C-" + phone.substring(5, 8) + "." + phone.substring(8),
                RescueVehicleKind.SERVICE_VAN, null, vehicleStatus));
        return company;
    }

    @Test
    void search_returnsOnlyEligibleCompanies_withQuote() throws Exception {
        Company ok = companyWith("0922222201", CompanyStatus.APPROVED, RescueVehicleStatus.AVAILABLE);
        companyWith("0922222202", CompanyStatus.APPROVED, RescueVehicleStatus.MAINTENANCE);
        companyWith("0922222203", CompanyStatus.PENDING, RescueVehicleStatus.AVAILABLE);
        companyWith("0922222204", CompanyStatus.SUSPENDED, RescueVehicleStatus.AVAILABLE);

        call(post("/api/matching/search"), userToken, SEARCH)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].companyId").value(ok.getId()))
                .andExpect(jsonPath("$[0].companyPhone").value("0981000000"))
                .andExpect(jsonPath("$[0].distanceKm").value(0.0))
                .andExpect(jsonPath("$[0].etaMinutes").value(5))
                .andExpect(jsonPath("$[0].estimatedPrice").value(45_000))
                // dmax = 0 → số hạng khoảng cách = 1; giá = giámax → 0: 0.6 + 0.3·3/5 = 0.78
                .andExpect(jsonPath("$[0].score").value(0.78))
                .andExpect(jsonPath("$[0].reasons[0]").value("Cách 0,0 km"))
                .andExpect(jsonPath("$[0].reasons[1]").value("Chưa có đánh giá"));
    }

    @Test
    void search_noCompany_returnsEmptyList() throws Exception {
        call(post("/api/matching/search"), userToken, SEARCH)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void search_missingFields_returns400() throws Exception {
        call(post("/api/matching/search"), userToken, "{\"lat\": 50, \"lng\": 105.8}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.serviceCode").value("Vui lòng chọn dịch vụ"))
                .andExpect(jsonPath("$.details.vehicleType").value("Vui lòng chọn loại xe"))
                .andExpect(jsonPath("$.details.lat").value("Toạ độ phải nằm trong lãnh thổ Việt Nam"));
    }

    @Test
    void search_byCompanyAccount_returns403() throws Exception {
        String companyToken = tokenFor(createCompanyAccount("0922222209", CompanyStatus.APPROVED));
        call(post("/api/matching/search"), companyToken, SEARCH)
                .andExpect(status().isForbidden());
    }
}
