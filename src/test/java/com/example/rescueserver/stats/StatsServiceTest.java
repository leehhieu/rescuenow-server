package com.example.rescueserver.stats;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.review.Review;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * UC-33, UC-43 trên một bộ dữ liệu cố định, mọi số mong đợi tính tay:
 * <pre>
 * Công ty A: R1 COMPLETED (nhận sau 10 phút, giá cuối 100 000) · R2 COMPLETED (20 phút, 50 000)
 *            R3 EXPIRED · R4 CANCELLED (chưa từng nhận) · R5 ACCEPTED (6 phút)
 *            đánh giá R1 = 5 sao, R2 = 2 sao nhưng bị ẩn
 * Công ty B: R6 EXPIRED · R7 COMPLETED (4 phút, 30 000), đánh giá 4 sao
 * </pre>
 */
class StatsServiceTest extends IntegrationTestBase {

    private static final Instant T0 = Instant.parse("2026-11-20T02:00:00Z");

    private User companyA;
    private User companyB;
    private User customer;
    private int plate;

    @BeforeEach
    void setUp() {
        companyA = createCompanyAccount("0922222201", CompanyStatus.APPROVED);
        companyB = createCompanyAccount("0922222202", CompanyStatus.APPROVED);
        customer = createUser("0911111111", Role.USER);

        RescueRequest r1 = completed(companyA.getCompany(), 10, 100_000);
        RescueRequest r2 = completed(companyA.getCompany(), 20, 50_000);
        expired(companyA.getCompany());
        cancelled(companyA.getCompany());
        accepted(companyA.getCompany(), 6);
        expired(companyB.getCompany());
        RescueRequest r7 = completed(companyB.getCompany(), 4, 30_000);

        reviewRepository.save(new Review(r1, 5, "Tốt", T0.plus(Duration.ofHours(2))));
        Review hidden = new Review(r2, 2, "Chậm", T0.plus(Duration.ofHours(3)));
        hidden.hide();
        reviewRepository.save(hidden);
        reviewRepository.save(new Review(r7, 4, null, T0.plus(Duration.ofHours(4))));
    }

    private RescueRequest newRequest(Company company) {
        return new RescueRequest(customer, company, null,
                new RescueRequest.Incident(VehicleType.MOTORBIKE, "Xe máy bị thủng lốp", 21.0, 105.8,
                        "ĐH Bách khoa Hà Nội", IncidentCategory.TIRE, Urgency.MEDIUM, ServiceCode.TIRE_REPAIR),
                new RescueRequest.Quote(1.0, 50_000, 8), T0);
    }

    private RescueVehicle vehicle(Company company) {
        plate++;
        return vehicleRepository.save(new RescueVehicle(company, "29C-100.%02d".formatted(plate),
                RescueVehicleKind.SERVICE_VAN, null, RescueVehicleStatus.AVAILABLE));
    }

    private RescueRequest accepted(Company company, int acceptAfterMinutes) {
        RescueRequest r = newRequest(company);
        r.accept(vehicle(company), "Trần Văn Bình", 10, T0.plus(Duration.ofMinutes(acceptAfterMinutes)));
        return requestRepository.save(r);
    }

    private RescueRequest completed(Company company, int acceptAfterMinutes, long finalPrice) {
        RescueRequest r = newRequest(company);
        RescueVehicle v = vehicle(company);
        Instant acceptedAt = T0.plus(Duration.ofMinutes(acceptAfterMinutes));
        r.accept(v, "Trần Văn Bình", 10, acceptedAt);
        r.start(acceptedAt.plus(Duration.ofMinutes(10)));
        r.complete(finalPrice, acceptedAt.plus(Duration.ofMinutes(40)));
        vehicleRepository.save(v);
        return requestRepository.save(r);
    }

    private void expired(Company company) {
        RescueRequest r = newRequest(company);
        r.expire(T0.plus(Duration.ofMinutes(6)));
        requestRepository.save(r);
    }

    private void cancelled(Company company) {
        RescueRequest r = newRequest(company);
        r.cancel(T0.plus(Duration.ofMinutes(2)));
        requestRepository.save(r);
    }

    @Test
    void companyStats_matchHandCalculation() throws Exception {
        call(get("/api/company/stats"), tokenFor(companyA), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalRequests").value(5))
                .andExpect(jsonPath("$.byStatus.COMPLETED").value(2))
                .andExpect(jsonPath("$.byStatus.EXPIRED").value(1))
                .andExpect(jsonPath("$.byStatus.CANCELLED").value(1))
                .andExpect(jsonPath("$.byStatus.ACCEPTED").value(1))
                .andExpect(jsonPath("$.byStatus.PENDING").value(0))
                // đã nhận 3 (R1, R2, R5) / (3 + 1 hết hạn); R4 huỷ không tính
                .andExpect(jsonPath("$.acceptanceRate").value(0.75))
                .andExpect(jsonPath("$.avgResponseMinutes").value(12.0))   // (10 + 20 + 6) / 3
                .andExpect(jsonPath("$.revenue").value(150_000))
                // bài 2 sao bị ẩn không tính
                .andExpect(jsonPath("$.ratingAvg").value(5.0))
                .andExpect(jsonPath("$.ratingCount").value(1))
                .andExpect(jsonPath("$.recentReviews.length()").value(1))
                .andExpect(jsonPath("$.recentReviews[0].rating").value(5));
    }

    @Test
    void adminStats_matchHandCalculation() throws Exception {
        String admin = tokenFor(createUser("0900000001", Role.ADMIN));

        call(get("/api/admin/stats"), admin, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.requestsByStatus.COMPLETED").value(3))
                .andExpect(jsonPath("$.requestsByStatus.EXPIRED").value(2))
                .andExpect(jsonPath("$.requestsByService.TIRE_REPAIR").value(7))
                .andExpect(jsonPath("$.requestsByService.TOWING").value(0))
                .andExpect(jsonPath("$.acceptanceRate").value(0.667))   // 4 / (4 + 2)
                .andExpect(jsonPath("$.expiredRate").value(0.333))      // 2 / (4 + 2)
                .andExpect(jsonPath("$.avgResponseMinutes").value(10.0)) // (10 + 20 + 6 + 4) / 4
                .andExpect(jsonPath("$.avgRating").value(4.5))           // (5 + 4) / 2, bài ẩn không tính
                .andExpect(jsonPath("$.reviewCount").value(2))
                .andExpect(jsonPath("$.usersByRole.USER").value(1))
                .andExpect(jsonPath("$.usersByRole.COMPANY").value(2))
                .andExpect(jsonPath("$.usersByRole.ADMIN").value(1))
                .andExpect(jsonPath("$.companiesByStatus.APPROVED").value(2))
                .andExpect(jsonPath("$.companiesByStatus.PENDING").value(0));
    }

    @Test
    void companyWithoutData_hasNullRates_andZeroCounts() throws Exception {
        User fresh = createCompanyAccount("0922222203", CompanyStatus.PENDING);

        call(get("/api/company/stats"), tokenFor(fresh), null)
                .andExpect(status().isOk())   // công ty chờ duyệt vẫn xem được thống kê của mình
                .andExpect(jsonPath("$.totalRequests").value(0))
                .andExpect(jsonPath("$.acceptanceRate").doesNotExist())
                .andExpect(jsonPath("$.avgResponseMinutes").doesNotExist())
                .andExpect(jsonPath("$.ratingAvg").doesNotExist())
                .andExpect(jsonPath("$.revenue").value(0))
                .andExpect(jsonPath("$.recentReviews.length()").value(0));
    }

    @Test
    void statsEndpoints_requireTheRightRole() throws Exception {
        call(get("/api/admin/stats"), tokenFor(companyA), null).andExpect(status().isForbidden());
        call(get("/api/company/stats"), tokenFor(customer), null).andExpect(status().isForbidden());
    }
}
