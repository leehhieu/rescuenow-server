package com.example.rescueserver.company;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-30: bảng giá dịch vụ của công ty. */
class CompanyServiceControllerTest extends IntegrationTestBase {

    private String token;
    private String otherToken;

    @BeforeEach
    void setUp() {
        token = tokenFor(createCompanyAccount("0922222201", CompanyStatus.APPROVED));
        otherToken = tokenFor(createCompanyAccount("0922222202", CompanyStatus.APPROVED));
    }

    private static String service(String code, String type, long base, long perKm) {
        return """
                {"serviceCode": "%s", "vehicleType": "%s", "basePrice": %d, "pricePerKm": %d}
                """.formatted(code, type, base, perKm);
    }

    private long createService(String tokenToUse, String code, String type) throws Exception {
        String body = call(post("/api/company/services"), tokenToUse, service(code, type, 50_000, 5_000))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    @Test
    void createUpdateDelete_ownService() throws Exception {
        long id = createService(token, "TIRE_REPAIR", "MOTORBIKE");

        call(get("/api/company/services"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].serviceCode").value("TIRE_REPAIR"))
                .andExpect(jsonPath("$[0].active").value(true));

        call(put("/api/company/services/" + id), token,
                "{\"serviceCode\": \"TIRE_REPAIR\", \"vehicleType\": \"MOTORBIKE\", \"basePrice\": 60000, "
                        + "\"pricePerKm\": 6000, \"active\": false}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.basePrice").value(60_000))
                .andExpect(jsonPath("$.active").value(false));

        call(delete("/api/company/services/" + id), token, null).andExpect(status().isNoContent());
        call(get("/api/company/services"), token, null).andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void sameServiceAndVehicleType_returns409_butOtherVehicleTypeIsFine() throws Exception {
        createService(token, "TIRE_REPAIR", "MOTORBIKE");

        call(post("/api/company/services"), token, service("TIRE_REPAIR", "MOTORBIKE", 70_000, 5_000))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"));
        createService(token, "TIRE_REPAIR", "CAR");
        // Công ty khác vẫn được có cùng dịch vụ
        createService(otherToken, "TIRE_REPAIR", "MOTORBIKE");
    }

    @Test
    void updateIntoExistingCombination_returns409() throws Exception {
        createService(token, "TIRE_REPAIR", "MOTORBIKE");
        long second = createService(token, "TOWING", "MOTORBIKE");

        call(put("/api/company/services/" + second), token, service("TIRE_REPAIR", "MOTORBIKE", 1, 1))
                .andExpect(status().isConflict());
    }

    @Test
    void otherCompanysService_returns404() throws Exception {
        long othersId = createService(otherToken, "TIRE_REPAIR", "MOTORBIKE");

        call(put("/api/company/services/" + othersId), token, service("TIRE_REPAIR", "MOTORBIKE", 1, 1))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        call(delete("/api/company/services/" + othersId), token, null)
                .andExpect(status().isNotFound());
    }

    @Test
    void negativePrice_returns400() throws Exception {
        call(post("/api/company/services"), token, service("TIRE_REPAIR", "MOTORBIKE", -1, 5_000))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.basePrice").value("Giá cơ bản từ 0 đến 10.000.000 đ"));
    }

    @Test
    void priceAboveLimit_returns400() throws Exception {
        call(post("/api/company/services"), token, service("TOWING", "CAR", 10_000_001, 1_000_001))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.basePrice").exists())
                .andExpect(jsonPath("$.details.pricePerKm").value("Giá theo km từ 0 đến 1.000.000 đ"));
    }

    @Test
    void unknownServiceCode_returns400Malformed() throws Exception {
        call(post("/api/company/services"), token, service("BAY_TRUC_THANG", "CAR", 1, 1))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void pendingCompany_canStillManageServices() throws Exception {
        String pendingToken = tokenFor(createCompanyAccount("0922222203", CompanyStatus.PENDING));
        createService(pendingToken, "JUMP_START", "CAR");
    }
}
