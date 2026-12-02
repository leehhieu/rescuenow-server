package com.example.rescueserver.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * BR-01: bảng chuyển trạng thái công ty, đủ 4 trạng thái × 4 hành động. Chỉ 4 ô hợp lệ, 12 ô còn lại phải ném
 * {@code INVALID_STATE_TRANSITION} và giữ nguyên trạng thái.
 */
class CompanyStatusTest {

    @ParameterizedTest(name = "{0} --{1}--> {2}")
    @CsvSource({
            "PENDING,   approve,    APPROVED",
            "PENDING,   reject,     REJECTED",
            "PENDING,   suspend,    INVALID",
            "PENDING,   reactivate, INVALID",
            "APPROVED,  approve,    INVALID",
            "APPROVED,  reject,     INVALID",
            "APPROVED,  suspend,    SUSPENDED",
            "APPROVED,  reactivate, INVALID",
            "REJECTED,  approve,    INVALID",
            "REJECTED,  reject,     INVALID",
            "REJECTED,  suspend,    INVALID",
            "REJECTED,  reactivate, INVALID",
            "SUSPENDED, approve,    INVALID",
            "SUSPENDED, reject,     INVALID",
            "SUSPENDED, suspend,    INVALID",
            "SUSPENDED, reactivate, APPROVED"
    })
    void transitionTable(CompanyStatus from, String action, String expected) {
        Company company = companyIn(from);

        if ("INVALID".equals(expected)) {
            assertThatThrownBy(() -> apply(company, action))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).code())
                    .isEqualTo(ErrorCode.INVALID_STATE_TRANSITION);
            assertThat(company.getStatus()).isEqualTo(from);
        } else {
            apply(company, action);
            assertThat(company.getStatus()).isEqualTo(CompanyStatus.valueOf(expected));
        }
    }

    @ParameterizedTest
    @CsvSource({"reject, Hồ sơ thiếu giấy phép", "suspend, Nhiều phản ánh về giá"})
    void rejectAndSuspendKeepNote_reactivateClearsIt(String action, String note) {
        Company company = companyIn("reject".equals(action) ? CompanyStatus.PENDING : CompanyStatus.APPROVED);
        if ("reject".equals(action)) {
            company.reject(note);
        } else {
            company.suspend(note);
            assertThat(company.getStatusNote()).isEqualTo(note);
            company.reactivate();
            note = null;
        }
        assertThat(company.getStatusNote()).isEqualTo(note);
    }

    private static Company companyIn(CompanyStatus status) {
        Company company = new Company("Công ty thử", "0101999999", "1 Đường Thử, Hà Nội", "0981000000",
                21.0, 105.8, 10, Instant.parse("2026-12-01T00:00:00Z"));
        switch (status) {
            case PENDING -> { }
            case APPROVED -> company.approve();
            case REJECTED -> company.reject("Lý do thử");
            case SUSPENDED -> {
                company.approve();
                company.suspend("Lý do thử");
            }
        }
        return company;
    }

    private static void apply(Company company, String action) {
        switch (action) {
            case "approve" -> company.approve();
            case "reject" -> company.reject("Lý do thử");
            case "suspend" -> company.suspend("Lý do thử");
            case "reactivate" -> company.reactivate();
            default -> throw new IllegalArgumentException(action);
        }
    }
}
