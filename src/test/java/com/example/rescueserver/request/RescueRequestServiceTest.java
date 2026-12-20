package com.example.rescueserver.request;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.company.RescueVehicleStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-10, UC-13, UC-14, UC-16 · BR-03, BR-04, BR-05 — phía người dùng, qua API thật trên H2. */
class RescueRequestServiceTest extends RequestTestBase {

    private UserFixture user;
    private CompanyFixture company;

    @BeforeEach
    void setUp() {
        user = user("0911111111");
        company = company("0922222201");
    }

    @Test
    void create_returnsPending_withServerComputedQuote_aiBlock_andTimeline() throws Exception {
        long classificationId = classify(user.token());

        call(post("/api/requests"), user.token(),
                createBody(classificationId, company.company().getId(), "ENGINE", "HIGH"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.description").value("Xe máy bị thủng lốp trước cổng trường"))
                // người dùng sửa loại sự cố so với gợi ý AI (human-in-the-loop) — cả hai được giữ
                .andExpect(jsonPath("$.category").value("ENGINE"))
                .andExpect(jsonPath("$.ai.category").value("TIRE"))
                .andExpect(jsonPath("$.ai.source").value("RULE"))
                .andExpect(jsonPath("$.distanceKm").value(0.0))
                .andExpect(jsonPath("$.estimatedPrice").value(45_000))
                .andExpect(jsonPath("$.etaMinutes").value(5))
                .andExpect(jsonPath("$.company.id").value(company.company().getId()))
                .andExpect(jsonPath("$.assignment").doesNotExist())
                .andExpect(jsonPath("$.expectedArrivalAt").doesNotExist())
                .andExpect(jsonPath("$.timeline.length()").value(1))
                .andExpect(jsonPath("$.timeline[0].fromStatus").doesNotExist())
                .andExpect(jsonPath("$.timeline[0].toStatus").value("PENDING"))
                .andExpect(jsonPath("$.timeline[0].actorRole").value("USER"))
                .andExpect(jsonPath("$.canCancel").value(true))
                .andExpect(jsonPath("$.canReview").value(false));
    }

    @Test
    void create_priceAndEtaFollowFormula_atRealDistance() throws Exception {
        // Sự cố ở Ngã Tư Sở (21.0029, 105.8203), công ty ở Bách khoa → ≈ 2,4 km
        long classificationId = classify(user.token());
        String body = createBody(classificationId, company.company().getId())
                .replace("\"lat\": 21.0050, \"lng\": 105.8430", "\"lat\": 21.0029, \"lng\": 105.8203");

        call(post("/api/requests"), user.token(), body)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.distanceKm").value(2.4))
                .andExpect(jsonPath("$.estimatedPrice").value(57_000))   // 45 000 + 5 000 × 2,4 = 57 000
                .andExpect(jsonPath("$.etaMinutes").value(11));          // ceil(5 + 2,4 / 25 × 60) = ceil(10,76)
    }

    @Test
    void secondOpenRequest_returns422_BR04() throws Exception {
        createRequest(user, company);

        postCreate(user.token(), company.company().getId())
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("OPEN_REQUEST_EXISTS"));
    }

    @Test
    void classificationOfAnotherUser_returns422() throws Exception {
        UserFixture other = user("0911111112");
        long othersClassification = classify(other.token());

        call(post("/api/requests"), user.token(), createBody(othersClassification, company.company().getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CLASSIFICATION_INVALID"));
        call(post("/api/requests"), user.token(), createBody(987654, company.company().getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("CLASSIFICATION_INVALID"));
        assertThat(requestRepository.count()).isZero();
    }

    /** ADR-020: yêu cầu tạo không qua AI (form tự điền, danh sách công ty) không có classificationId. */
    @Test
    void missingClassification_isAllowed_andStoredWithoutAi() throws Exception {
        call(post("/api/requests"), user.token(),
                createBody(0, company.company().getId()).replace("\"classificationId\": 0,", ""))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.ai").doesNotExist());
        assertThat(requestRepository.findAll()).singleElement()
                .satisfies(r -> assertThat(r.getClassification()).isNull());
    }

    @Test
    void companySuspendedAfterSearch_returns422_companyNotEligible() throws Exception {
        long classificationId = classify(user.token());
        company.company().suspend("Tạm khoá để kiểm tra");
        companyRepository.save(company.company());

        call(post("/api/requests"), user.token(), createBody(classificationId, company.company().getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_ELIGIBLE"));
    }

    @Test
    void onlyVehicleMovedToMaintenanceAfterSearch_returns422_companyNotEligible() throws Exception {
        long classificationId = classify(user.token());
        company.vehicle().updateDetails(company.vehicle().getPlateNo(), company.vehicle().getVehicleKind(), null,
                RescueVehicleStatus.MAINTENANCE);
        vehicleRepository.save(company.vehicle());

        call(post("/api/requests"), user.token(), createBody(classificationId, company.company().getId()))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_ELIGIBLE"));
    }

    @Test
    void unknownCompany_returns422() throws Exception {
        call(post("/api/requests"), user.token(), createBody(classify(user.token()), 999_999))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("COMPANY_NOT_ELIGIBLE"));
    }

    @Test
    void invalidBody_returns400_withFieldMessages() throws Exception {
        call(post("/api/requests"), user.token(),
                "{\"description\": \"ngắn\", \"addressText\": \"abc\", \"lat\": 21.0, \"lng\": 105.8}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.description").value("Mô tả sự cố phải từ 10 đến 1000 ký tự"))
                .andExpect(jsonPath("$.details.addressText").value("Địa chỉ phải từ 5 đến 255 ký tự"))
                .andExpect(jsonPath("$.details.category").value("Vui lòng chọn loại sự cố"))
                .andExpect(jsonPath("$.details.urgency").value("Vui lòng chọn mức khẩn cấp"))
                .andExpect(jsonPath("$.details.serviceCode").value("Vui lòng chọn dịch vụ"))
                .andExpect(jsonPath("$.details.vehicleType").value("Vui lòng chọn loại xe"))
                .andExpect(jsonPath("$.details.companyId").value("Vui lòng chọn đơn vị cứu hộ"));
    }

    @Test
    void cancelPending_isAllowed_BR05_andRecordsReason() throws Exception {
        long id = createRequest(user, company);

        call(post("/api/requests/" + id + "/cancel"), user.token(), "{\"reason\": \"  Đã tự sửa được  \"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"))
                .andExpect(jsonPath("$.canCancel").value(false))
                .andExpect(jsonPath("$.timeline.length()").value(2))
                .andExpect(jsonPath("$.timeline[1].fromStatus").value("PENDING"))
                .andExpect(jsonPath("$.timeline[1].toStatus").value("CANCELLED"))
                .andExpect(jsonPath("$.timeline[1].note").value("Đã tự sửa được"));
    }

    @Test
    void cancelAccepted_returns409_BR05() throws Exception {
        long id = createRequest(user, company);
        call(post("/api/company/requests/" + id + "/accept"), company.token(),
                acceptBody(company.vehicle().getId(), null))
                .andExpect(status().isOk());

        call(post("/api/requests/" + id + "/cancel"), user.token(), null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"))
                .andExpect(jsonPath("$.message")
                        .value("Không thể huỷ khi yêu cầu đang ở trạng thái \"Đã tiếp nhận\""));
        assertThat(statusOf(id)).isEqualTo(RequestStatus.ACCEPTED);
    }

    @Test
    void cancelledRequest_allowsNewRequest() throws Exception {
        long first = createRequest(user, company);
        call(post("/api/requests/" + first + "/cancel"), user.token(), null).andExpect(status().isOk());

        postCreate(user.token(), company.company().getId()).andExpect(status().isCreated());
    }

    @Test
    void otherUsersRequest_returns404_forGetAndCancel() throws Exception {
        long id = createRequest(user, company);
        UserFixture other = user("0911111112");

        call(get("/api/requests/" + id), other.token(), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy yêu cầu cứu hộ"));
        call(post("/api/requests/" + id + "/cancel"), other.token(), null)
                .andExpect(status().isNotFound());
        assertThat(statusOf(id)).isEqualTo(RequestStatus.PENDING);
    }

    @Test
    void active_returns204WhenNone_thenTheOpenRequest() throws Exception {
        call(get("/api/requests/me/active"), user.token(), null).andExpect(status().isNoContent());

        long id = createRequest(user, company);

        call(get("/api/requests/me/active"), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void history_listsNewestFirst_withPrice() throws Exception {
        long first = createRequest(user, company);
        call(post("/api/requests/" + first + "/cancel"), user.token(), null).andExpect(status().isOk());
        long second = createRequest(user, company);

        call(get("/api/requests/me"), user.token(), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(second))
                .andExpect(jsonPath("$[0].companyName").value(company.company().getName()))
                .andExpect(jsonPath("$[0].price").value(45_000))
                .andExpect(jsonPath("$[1].status").value("CANCELLED"));
    }

    @Test
    void companyAccount_cannotUseUserEndpoints() throws Exception {
        call(get("/api/requests/me"), company.token(), null).andExpect(status().isForbidden());
    }
}
