package com.example.rescueserver.seed;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.util.GeoUtils;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.request.RequestStatusHistory;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.review.Review;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

/** Seed lịch sử (Plan/01-du-lieu.md mục 5.5) nhất quán: trạng thái cuối, lịch sử khớp, điểm công ty khớp đánh giá. */
class HistorySeedTest extends IntegrationTestBase {

    @Autowired
    private DataSeeder seeder;

    @Test
    @Transactional
    void seed_createsTwentyFinishedRequests_withConsistentHistory() {
        seeder.seedIfEmpty();

        List<RescueRequest> requests = requestRepository.findAll();
        assertThat(requests).hasSize(20);
        Map<RequestStatus, Long> byStatus = requests.stream()
                .collect(Collectors.groupingBy(RescueRequest::getStatus, Collectors.counting()));
        assertThat(byStatus).containsOnly(Map.entry(RequestStatus.COMPLETED, 12L),
                Map.entry(RequestStatus.CANCELLED, 4L), Map.entry(RequestStatus.EXPIRED, 4L));

        for (RescueRequest r : requests) {
            List<RequestStatusHistory> timeline = historyRepository.findTimeline(r.getId());
            assertThat(timeline.getFirst().getFromStatus()).isNull();
            assertThat(timeline.getFirst().getActor().getId()).isEqualTo(r.getUser().getId());
            assertThat(timeline.getLast().getToStatus()).as("dòng lịch sử cuối của yêu cầu %d", r.getId())
                    .isEqualTo(r.getStatus());
            assertThat(r.getClassification()).isNull();
            assertThat(r.getCreatedAt()).isAfter(clock.instant().minus(Duration.ofDays(31)));
            // Điểm sự cố nằm trong bán kính phục vụ của công ty
            Company c = r.getCompany();
            assertThat(GeoUtils.distanceKm(c.getLat(), c.getLng(), r.getLat(), r.getLng()))
                    .isLessThanOrEqualTo(c.getServiceRadiusKm());
            switch (r.getStatus()) {
                case COMPLETED -> {
                    assertThat(timeline).hasSize(4);
                    assertThat(r.getVehicle()).isNotNull();
                    assertThat(r.getStaffName()).isNotBlank();
                    long acceptMinutes = Duration.between(r.getCreatedAt(), r.getAcceptedAt()).toMinutes();
                    long workMinutes = Duration.between(r.getAcceptedAt(), r.getCompletedAt()).toMinutes();
                    assertThat(acceptMinutes).isBetween(5L, 20L);
                    assertThat(workMinutes).isBetween(30L, 90L);
                    assertThat((double) r.getFinalPrice()).isBetween(r.getEstimatedPrice() * 0.8,
                            r.getEstimatedPrice() * 1.2);
                }
                case CANCELLED -> {
                    assertThat(timeline).hasSize(2);
                    assertThat(timeline.getLast().getActor().getId()).isEqualTo(r.getUser().getId());
                    assertThat(timeline.getLast().getNote()).isNotBlank();
                }
                case EXPIRED -> {
                    assertThat(timeline).hasSize(2);
                    assertThat(timeline.getLast().getActor()).isNull();
                    assertThat(timeline.getLast().getNote()).isEqualTo("Quá thời gian chờ");
                }
                default -> throw new AssertionError("Seed có yêu cầu đang mở: " + r.getId());
            }
        }

        // Một người dùng demo có cả 20 yêu cầu, mỗi công ty C1–C5 4 yêu cầu
        assertThat(requests.stream().collect(Collectors.groupingBy(r -> r.getUser().getPhone(), Collectors.counting()))
                .values()).hasSize(1).containsOnly(20L);
        assertThat(requests.stream().collect(Collectors.groupingBy(r -> r.getCompany().getId(), Collectors.counting()))
                .values()).hasSize(5).containsOnly(4L);
        // Mọi xe đã về sẵn sàng (trừ xe bảo trì của C6)
        assertThat(vehicleRepository.findAll()).filteredOn(v -> v.getStatus() == RescueVehicleStatus.BUSY).isEmpty();
    }

    @Test
    @Transactional
    void seed_createsTenReviews_andCompanyRatingsMatchVisibleReviews() {
        seeder.seedIfEmpty();

        List<Review> reviews = reviewRepository.findAll();
        assertThat(reviews).hasSize(10);
        assertThat(reviews).allSatisfy(r -> {
            assertThat(r.getRating()).isBetween(3, 5);
            assertThat(r.getRequest().getStatus()).isEqualTo(RequestStatus.COMPLETED);
            assertThat(r.isHidden()).isFalse();
        });
        assertThat(reviews).filteredOn(r -> HistorySeeder.VIOLATING_COMMENT.equals(r.getComment())).hasSize(1);

        Map<Company, List<Review>> byCompany = reviews.stream()
                .collect(Collectors.groupingBy(r -> r.getRequest().getCompany()));
        for (Company company : companyRepository.findAll()) {
            List<Review> own = byCompany.getOrDefault(company, List.of());
            assertThat(company.getRatingCount()).as(company.getName()).isEqualTo(own.size());
            double expected = own.stream().mapToInt(Review::getRating).average().orElse(0);
            assertThat(company.getRatingAvg()).as(company.getName()).isCloseTo(expected,
                    org.assertj.core.data.Offset.offset(1e-9));
        }
    }

    @Test
    void seedTwice_doesNotDuplicateHistory() {
        seeder.seedIfEmpty();
        seeder.seedIfEmpty();

        assertThat(requestRepository.count()).isEqualTo(20);
        assertThat(reviewRepository.count()).isEqualTo(10);
    }

    @Test
    void finalPrice_roundsToThousand() {
        assertThat(HistorySeeder.finalPrice(64_000, 10)).isEqualTo(70_000);   // 70 400 → 70 000
        assertThat(HistorySeeder.finalPrice(65_000, -10)).isEqualTo(59_000);  // 58 500 → 59 000 (nửa lên)
        assertThat(HistorySeeder.finalPrice(45_000, 0)).isEqualTo(45_000);
    }
}
