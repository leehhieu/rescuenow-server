package com.example.rescueserver.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-31: xe cứu hộ. */
class CompanyVehicleControllerTest extends IntegrationTestBase {

    private String token;

    @BeforeEach
    void setUp() {
        token = tokenFor(createCompanyAccount("0922222201", CompanyStatus.APPROVED));
    }

    private static String vehicle(String plate, String status) {
        String statusJson = status == null ? "null" : "\"" + status + "\"";
        return """
                {"plateNo": "%s", "vehicleKind": "TOW_TRUCK", "equipment": "  Cần cẩu  ", "status": %s}
                """.formatted(plate, statusJson);
    }

    private long createVehicle(String tokenToUse, String plate) throws Exception {
        String body = call(post("/api/company/vehicles"), tokenToUse, vehicle(plate, "AVAILABLE"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }

    @Test
    void lowercasePlate_isStoredUppercase() throws Exception {
        call(post("/api/company/vehicles"), token, vehicle("29c-123.45", null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plateNo").value("29C-123.45"))
                .andExpect(jsonPath("$.equipment").value("Cần cẩu"))
                .andExpect(jsonPath("$.status").value("AVAILABLE"));
    }

    @Test
    void badPlate_returns400() throws Exception {
        call(post("/api/company/vehicles"), token, vehicle("ABC-12", "AVAILABLE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.plateNo").value("Biển số không đúng định dạng (vd 29C-123.45)"));
    }

    @Test
    void busyStatusFromClient_returns400() throws Exception {
        call(post("/api/company/vehicles"), token, vehicle("29C-123.45", "BUSY"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.status").value("Chỉ được chọn trạng thái Sẵn sàng hoặc Bảo trì"));
        assertThat(vehicleRepository.count()).isZero();
    }

    @Test
    void duplicatePlate_evenAcrossCompanies_returns409() throws Exception {
        createVehicle(token, "29C-123.45");
        String otherToken = tokenFor(createCompanyAccount("0922222202", CompanyStatus.APPROVED));

        call(post("/api/company/vehicles"), otherToken, vehicle("29c-123.45", "AVAILABLE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Biển số đã được đăng ký"));
    }

    @Test
    void updateToMaintenance_thenBusyVehicleCannotBeChanged() throws Exception {
        long id = createVehicle(token, "29C-123.45");
        call(put("/api/company/vehicles/" + id), token, vehicle("29C-123.45", "MAINTENANCE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("MAINTENANCE"));

        // Hệ thống đặt BUSY khi xe đi làm nhiệm vụ (P5) — mô phỏng trực tiếp ở đây
        RescueVehicle vehicle = vehicleRepository.findById(id).orElseThrow();
        vehicle.markAvailable();
        vehicle.markBusy();
        vehicleRepository.save(vehicle);

        call(put("/api/company/vehicles/" + id), token, vehicle("29C-123.45", "AVAILABLE"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESOURCE_IN_USE"));
        call(delete("/api/company/vehicles/" + id), token, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESOURCE_IN_USE"));
    }

    @Test
    void deleteOwnVehicle_otherCompanysIs404() throws Exception {
        long id = createVehicle(token, "29C-123.45");
        String otherToken = tokenFor(createCompanyAccount("0922222202", CompanyStatus.APPROVED));

        call(delete("/api/company/vehicles/" + id), otherToken, null).andExpect(status().isNotFound());
        call(delete("/api/company/vehicles/" + id), token, null).andExpect(status().isNoContent());
        assertThat(vehicleRepository.count()).isZero();
    }

    @Test
    void deleteVehicleWithRescueHistory_returns409_resourceInUse() throws Exception {
        User account = createCompanyAccount("0922222203", CompanyStatus.APPROVED);
        String ownerToken = tokenFor(account);
        long id = createVehicle(ownerToken, "29C-123.45");
        // Một yêu cầu đã hoàn tất với xe này (đi qua đúng các bước nghiệp vụ, không gán trạng thái thẳng)
        RescueVehicle vehicle = vehicleRepository.findById(id).orElseThrow();
        RescueRequest request = new RescueRequest(createUser("0911111111", Role.USER), account.getCompany(), null,
                new RescueRequest.Incident(VehicleType.CAR, "Xe ô tô chết máy giữa đường", 21.0, 105.8,
                        "Hồ Hoàn Kiếm, Q. Hoàn Kiếm", IncidentCategory.ENGINE, Urgency.MEDIUM, ServiceCode.TOWING),
                new RescueRequest.Quote(1.0, 100_000, 8), clock.instant());
        request.accept(vehicle, "Trần Văn Bình", 8, clock.instant());
        request.start(clock.instant());
        request.complete(100_000, clock.instant());
        requestRepository.save(request);
        vehicleRepository.save(vehicle);

        call(delete("/api/company/vehicles/" + id), ownerToken, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("RESOURCE_IN_USE"))
                .andExpect(jsonPath("$.message").value("Xe đã có lịch sử cứu hộ, hãy chuyển sang Bảo trì thay vì xoá"));
        assertThat(vehicleRepository.existsById(id)).isTrue();
    }
}
