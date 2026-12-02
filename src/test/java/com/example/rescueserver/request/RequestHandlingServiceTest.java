package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-21…24 · BR-07 — phía công ty, qua API thật trên H2. */
class RequestHandlingServiceTest extends RequestTestBase {

    private UserFixture user;
    private CompanyFixture company;
    private long requestId;

    @BeforeEach
    void setUp() throws Exception {
        user = user("0911111111");
        company = company("0922222201");
        requestId = createRequest(user, company);
    }

    private String url(String action) {
        return "/api/company/requests/" + requestId + (action.isEmpty() ? "" : "/" + action);
    }

    private void accept() throws Exception {
        call(post(url("accept")), company.token(), acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk());
    }

    private RescueVehicleStatus vehicleStatus(RescueVehicle vehicle) {
        return vehicleRepository.findById(vehicle.getId()).orElseThrow().getStatus();
    }

    @Test
    void fullFlow_accept_start_complete_movesVehicleBusyThenAvailable() throws Exception {
        call(post(url("accept")), company.token(), acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.assignment.vehiclePlate").value(company.vehicle().getPlateNo()))
                .andExpect(jsonPath("$.assignment.staffName").value("Trần Văn Bình"))
                .andExpect(jsonPath("$.etaMinutes").value(5))   // bỏ trống → ETA gợi ý
                .andExpect(jsonPath("$.expectedArrivalAt").exists());
        assertThat(vehicleStatus(company.vehicle())).isEqualTo(RescueVehicleStatus.BUSY);

        call(post(url("start")), company.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        call(post(url("complete")), company.token(), "{\"finalPrice\": 60000, \"note\": \"Thay săm\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.finalPrice").value(60_000))
                .andExpect(jsonPath("$.timeline.length()").value(4))
                .andExpect(jsonPath("$.timeline[3].actorRole").value("COMPANY"))
                .andExpect(jsonPath("$.timeline[3].note").value("Thay săm"));
        assertThat(vehicleStatus(company.vehicle())).isEqualTo(RescueVehicleStatus.AVAILABLE);

        // Người dùng thấy cùng kết quả và được phép đánh giá
        call(get("/api/requests/" + requestId), user.token(), null)
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.canReview").value(true));
    }

    @Test
    void accept_withEnteredEta_isStored() throws Exception {
        call(post(url("accept")), company.token(), acceptBody(company.vehicle().getId(), 25))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etaMinutes").value(25));
    }

    @Test
    void otherCompany_cannotSeeOrAccept_returns404_BR07() throws Exception {
        CompanyFixture other = company("0922222202");

        call(get(url("")), other.token(), null).andExpect(status().isNotFound());
        call(post(url("accept")), other.token(), acceptBody(other.vehicle().getId(), null))
                .andExpect(status().isNotFound());
        assertThat(statusOf(requestId)).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void vehicleOfAnotherCompany_returns422_BR07() throws Exception {
        CompanyFixture other = company("0922222202");

        call(post(url("accept")), company.token(), acceptBody(other.vehicle().getId(), null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VEHICLE_NOT_AVAILABLE"));
        assertThat(vehicleStatus(other.vehicle())).isEqualTo(RescueVehicleStatus.AVAILABLE);
    }

    @Test
    void vehicleInMaintenance_returns422_andNothingChanges() throws Exception {
        RescueVehicle maintenance = addVehicle(company.company(), RescueVehicleStatus.MAINTENANCE);

        call(post(url("accept")), company.token(), acceptBody(maintenance.getId(), null))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VEHICLE_NOT_AVAILABLE"));
        assertThat(statusOf(requestId)).isEqualTo(RequestStatus.PENDING);
        assertThat(historyRepository.findTimeline(requestId)).hasSize(1);
    }

    @Test
    void acceptTwice_returns409() throws Exception {
        accept();
        RescueVehicle second = addVehicle(company.company(), RescueVehicleStatus.AVAILABLE);

        call(post(url("accept")), company.token(), acceptBody(second.getId(), null))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void startBeforeAccept_andCompleteBeforeStart_return409() throws Exception {
        call(post(url("start")), company.token(), null).andExpect(status().isConflict());
        accept();
        call(post(url("complete")), company.token(), "{\"finalPrice\": 60000}").andExpect(status().isConflict());
    }

    @Test
    void invalidAcceptAndCompleteBodies_return400() throws Exception {
        call(post(url("accept")), company.token(), "{\"staffName\": \"B\", \"etaMinutes\": 181}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.vehicleId").value("Vui lòng chọn xe cứu hộ"))
                .andExpect(jsonPath("$.details.staffName").value("Tên nhân viên phải từ 2 đến 100 ký tự"))
                .andExpect(jsonPath("$.details.etaMinutes").value("Thời gian đến dự kiến từ 1 đến 180 phút"));
        accept();
        call(post(url("start")), company.token(), null).andExpect(status().isOk());
        call(post(url("complete")), company.token(), "{\"finalPrice\": -1}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.finalPrice").value("Giá cuối từ 0 đến 50.000.000 đ"));
    }

    @Test
    void pendingCompany_returns403_companyNotApproved() throws Exception {
        CompanyFixture pending = company("0922222203", CompanyStatus.PENDING);

        call(get("/api/company/requests"), pending.token(), null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_APPROVED"));
    }

    @Test
    void suspendedCompany_canFinishAcceptedWork_butCannotAcceptNew() throws Exception {
        accept();
        // Xe đầu đã BUSY → cần xe thứ hai để công ty còn thoả BR-03 khi người dùng khác tạo yêu cầu
        RescueVehicle spare = addVehicle(company.company(), RescueVehicleStatus.AVAILABLE);
        UserFixture second = user("0911111112");
        long secondId = createRequest(second, company);   // tạo trước khi công ty bị khoá
        company.company().suspend("Tạm khoá để kiểm tra");
        companyRepository.save(company.company());

        call(get("/api/company/requests").param("group", "ACTIVE"), company.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        call(post(url("start")), company.token(), null).andExpect(status().isOk());
        call(post(url("complete")), company.token(), "{\"finalPrice\": 50000}").andExpect(status().isOk());

        call(post("/api/company/requests/" + secondId + "/accept"), company.token(), acceptBody(spare.getId(), null))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_APPROVED"));
    }

    @Test
    void customer_isHiddenWhilePending_andShownAfterAccept() throws Exception {
        call(get(url("")), company.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer").doesNotExist())
                .andExpect(jsonPath("$.company").doesNotExist());

        accept();

        call(get(url("")), company.token(), null)
                .andExpect(jsonPath("$.customer.fullName").value("Người dùng thử"))
                .andExpect(jsonPath("$.customer.phone").value("0911111111"));
    }

    @Test
    void pendingList_putsCriticalFirst_thenOldest() throws Exception {
        UserFixture second = user("0911111112");
        UserFixture third = user("0911111113");
        long medium = requestId;   // MEDIUM, tạo trước
        long critical = createRequestWith(second, "ACCIDENT", "CRITICAL");
        long low = createRequestWith(third, "FUEL", "LOW");

        call(get("/api/company/requests").param("group", "PENDING"), company.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(critical))
                .andExpect(jsonPath("$[1].id").value(medium))
                .andExpect(jsonPath("$[2].id").value(low));
    }

    @Test
    void doneList_containsFinishedRequestsOnly() throws Exception {
        call(post("/api/requests/" + requestId + "/cancel"), user.token(), null).andExpect(status().isOk());

        call(get("/api/company/requests").param("group", "DONE"), company.token(), null)
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].status").value("CANCELLED"));
        call(get("/api/company/requests").param("group", "PENDING"), company.token(), null)
                .andExpect(jsonPath("$.length()").value(0));
    }

    private long createRequestWith(UserFixture who, String category, String urgency) throws Exception {
        String body = call(post("/api/requests"), who.token(),
                createBody(classify(who.token()), company.company().getId(), category, urgency))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceFirst("^\\{\"id\"\\s*:\\s*(\\d+).*", "$1"));
    }
}
