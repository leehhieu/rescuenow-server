package com.example.rescueserver.matching;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.request.RequestTestBase;
import com.example.rescueserver.user.Role;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * UC-18 (ADR-018): danh sách đội cứu hộ gần + hồ sơ công khai. Vị trí truy vấn trùng vị trí mặc định của công ty
 * thử (21.0050, 105.8430, bán kính 10 km); dời công ty bằng {@link Company#updateProfile}.
 */
class CompanyDirectoryControllerTest extends RequestTestBase {

    private static final String AT = "lat=21.0050&lng=105.8430";

    private UserFixture user;

    @BeforeEach
    void setUp() {
        user = user("0911111111");
    }

    private Company moveTo(Company company, double lat) {
        company.updateProfile(company.getName(), company.getAddress(), company.getPhone(), lat, 105.8430,
                company.getServiceRadiusKm());
        return companyRepository.save(company);
    }

    /** Công ty đã duyệt, bán vá lốp xe máy nhưng không có xe nào {@code AVAILABLE}. */
    private Company companyWithoutFreeVehicle(String phone) {
        Company company = createCompanyAccount(phone, CompanyStatus.APPROVED).getCompany();
        serviceRepository.save(new OfferedService(company, ServiceCode.TIRE_REPAIR, VehicleType.MOTORBIKE,
                45_000, 5_000, true));
        addVehicle(company, RescueVehicleStatus.MAINTENANCE);
        return company;
    }

    @Test
    void nearby_selectableFirst_thenByDistance_flagsWhyNot() throws Exception {
        Company near = company("0922222201").company();                       // 0 km, chọn được
        Company farther = moveTo(company("0922222202").company(), 21.0150);   // ~1,1 km, chọn được
        Company busy = companyWithoutFreeVehicle("0922222203");               // 0 km nhưng hết xe
        Company outside = moveTo(company("0922222204").company(), 21.2050);   // ~22 km > bán kính 10 km
        company("0922222205", CompanyStatus.PENDING);
        company("0922222206", CompanyStatus.SUSPENDED);

        call(get("/api/matching/nearby?" + AT), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].companyId").value(contains(
                        near.getId().intValue(), farther.getId().intValue(),
                        busy.getId().intValue(), outside.getId().intValue())))
                .andExpect(jsonPath("$[0].distanceKm").value(0.0))
                .andExpect(jsonPath("$[0].etaMinutes").value(5))
                .andExpect(jsonPath("$[0].address").value("1 Đường Thử, Hà Nội"))
                .andExpect(jsonPath("$[0].services[0]").value("TIRE_REPAIR"))
                .andExpect(jsonPath("$[0].vehicleTypes[0]").value("MOTORBIKE"))
                .andExpect(jsonPath("$[0].inRange").value(true))
                .andExpect(jsonPath("$[0].hasAvailableVehicle").value(true))
                .andExpect(jsonPath("$[1].distanceKm").value(1.1))
                .andExpect(jsonPath("$[2].inRange").value(true))
                .andExpect(jsonPath("$[2].hasAvailableVehicle").value(false))
                .andExpect(jsonPath("$[3].inRange").value(false))
                .andExpect(jsonPath("$[3].hasAvailableVehicle").value(true))
                .andExpect(jsonPath("$[0]", not(hasKey("licenseNo"))))
                .andExpect(jsonPath("$[0]", not(hasKey("statusNote"))));
    }

    @Test
    void nearby_filterKeepsOnlyCompaniesWithActiveMatchingService() throws Exception {
        Company both = company("0922222201").company();
        serviceRepository.save(new OfferedService(both, ServiceCode.JUMP_START, VehicleType.CAR, 80_000, 8_000, true));
        Company inactiveCar = company("0922222202").company();
        serviceRepository.save(new OfferedService(inactiveCar, ServiceCode.JUMP_START, VehicleType.CAR,
                80_000, 8_000, false));

        call(get("/api/matching/nearby?" + AT + "&vehicleType=CAR"), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].companyId").value(contains(both.getId().intValue())))
                .andExpect(jsonPath("$[0].services").value(contains("TIRE_REPAIR", "JUMP_START")))
                .andExpect(jsonPath("$[0].vehicleTypes").value(contains("MOTORBIKE", "CAR")));

        call(get("/api/matching/nearby?" + AT + "&vehicleType=MOTORBIKE&serviceCode=TIRE_REPAIR"), user.token(), null)
                .andExpect(jsonPath("$.length()").value(2));
        call(get("/api/matching/nearby?" + AT + "&serviceCode=TOWING"), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void nearby_invalidCoordinates_returns400_andCompanyCannotCall() throws Exception {
        call(get("/api/matching/nearby?lat=50&lng=105.8"), user.token(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.lat").value("Toạ độ phải nằm trong lãnh thổ Việt Nam"));
        call(get("/api/matching/nearby"), user.token(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.lng").value("Toạ độ phải nằm trong lãnh thổ Việt Nam"));

        String companyToken = tokenFor(createCompanyAccount("0922222209", CompanyStatus.APPROVED));
        call(get("/api/matching/nearby?" + AT), companyToken, null).andExpect(status().isForbidden());
    }

    @Test
    void profile_activePricesWithEstimate_visibleReviewsOnly_newestFirst() throws Exception {
        CompanyFixture fx = company("0922222201");
        Company c = moveTo(fx.company(), 21.0383);   // ~3,7 km tới vị trí truy vấn
        serviceRepository.save(new OfferedService(c, ServiceCode.TOWING, VehicleType.CAR, 300_000, 15_000, false));

        review(fx, "0911111112", 5, "Đến nhanh");
        long hidden = review(fx, "0911111113", 1, "Quảng cáo");
        review(fx, "0911111114", 4, "Ổn");
        String adminToken = tokenFor(createUser("0900000001", Role.ADMIN));
        call(post("/api/admin/reviews/" + hidden + "/hide"), adminToken, null).andExpect(status().isOk());

        call(get("/api/matching/companies/" + c.getId() + "?" + AT), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.companyId").value(c.getId()))
                .andExpect(jsonPath("$.distanceKm").value(3.7))
                .andExpect(jsonPath("$.etaMinutes").value(14))
                .andExpect(jsonPath("$.serviceRadiusKm").value(10.0))
                .andExpect(jsonPath("$.inRange").value(true))
                .andExpect(jsonPath("$.ratingAvg").value(4.5))
                .andExpect(jsonPath("$.ratingCount").value(2))
                .andExpect(jsonPath("$.prices.length()").value(1))
                .andExpect(jsonPath("$.prices[0].serviceCode").value("TIRE_REPAIR"))
                // BR-11: 45 000 + 5 000 × 3,7 = 63 500 → 64 000
                .andExpect(jsonPath("$.prices[0].estimatedPrice").value(64_000))
                .andExpect(jsonPath("$.reviews[*].comment").value(contains("Ổn", "Đến nhanh")))
                .andExpect(jsonPath("$", not(hasKey("licenseNo"))))
                .andExpect(jsonPath("$.reviews[0]", not(hasKey("userName"))));
    }

    @Test
    void profile_notApprovedOrMissing_returns404_missingLocation_returns400() throws Exception {
        Company pending = company("0922222201", CompanyStatus.PENDING).company();
        call(get("/api/matching/companies/" + pending.getId() + "?" + AT), user.token(), null)
                .andExpect(status().isNotFound());
        call(get("/api/matching/companies/999999?" + AT), user.token(), null)
                .andExpect(status().isNotFound());
        call(get("/api/matching/companies/" + pending.getId()), user.token(), null)
                .andExpect(status().isBadRequest());
    }

    /** Một người dùng mới đi trọn vòng tới COMPLETED rồi đánh giá công ty; trả id đánh giá. */
    private long review(CompanyFixture fx, String phone, int rating, String comment) throws Exception {
        UserFixture reviewer = user(phone);
        long id = createRequest(reviewer, fx);
        String base = "/api/company/requests/" + id;
        call(post(base + "/accept"), fx.token(), acceptBody(fx.vehicle().getId(), null)).andExpect(status().isOk());
        call(post(base + "/start"), fx.token(), null).andExpect(status().isOk());
        call(post(base + "/complete"), fx.token(), "{\"finalPrice\": 50000}").andExpect(status().isOk());
        String body = call(post("/api/requests/" + id + "/review"), reviewer.token(),
                "{\"rating\": %d, \"comment\": \"%s\"}".formatted(rating, comment))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceFirst("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }
}
