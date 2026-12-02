package com.example.rescueserver.matching;

import static com.example.rescueserver.common.domain.ServiceCode.TIRE_REPAIR;
import static com.example.rescueserver.common.domain.ServiceCode.TOWING;
import static com.example.rescueserver.common.domain.VehicleType.CAR;
import static com.example.rescueserver.common.domain.VehicleType.MOTORBIKE;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;

import org.junit.jupiter.api.Test;

/** BR-03 (lọc) và công thức xếp hạng của {@link WeightedScoreMatchingStrategy} — unit test, không cần Spring. */
class MatchingStrategyTest {

    /** Sự cố ở ĐH Bách khoa; 0.01 độ vĩ ≈ 1,11 km. */
    private static final double LAT = 21.0050;
    private static final double LNG = 105.8430;
    private static final MatchQuery QUERY = new MatchQuery(TIRE_REPAIR, MOTORBIKE, LAT, LNG);

    private final MatchingStrategy strategy = new WeightedScoreMatchingStrategy(
            new UrbanSpeedEtaStrategy(new EtaProperties(5, 25.0)), new PriceCalculator());

    private static Company company(String name, double latOffset, CompanyStatus status) {
        Company company = new Company(name, "0101000001", "1 Đường Thử, Hà Nội", "0981000000",
                LAT + latOffset, LNG, 10, Instant.parse("2026-11-01T00:00:00Z"));
        switch (status) {
            case PENDING -> { }
            case APPROVED -> company.approve();
            case REJECTED -> company.reject("Hồ sơ không hợp lệ");
            case SUSPENDED -> {
                company.approve();
                company.suspend("Tạm khoá để kiểm tra");
            }
        }
        return company;
    }

    private static MatchCandidate candidate(Company company, long basePrice) {
        return new MatchCandidate(company, new OfferedService(company, TIRE_REPAIR, MOTORBIKE, basePrice, 5000, true),
                true);
    }

    private static MatchCandidate approved(String name, double latOffset) {
        return candidate(company(name, latOffset, CompanyStatus.APPROVED), 50_000);
    }

    // ---- Lọc BR-03 ----

    @Test
    void onlyApprovedCompaniesAreEligible() {
        List<MatchCandidate> candidates = new ArrayList<>();
        for (CompanyStatus status : CompanyStatus.values()) {
            candidates.add(candidate(company(status.name(), 0.01, status), 50_000));
        }

        assertThat(strategy.rank(QUERY, candidates, 5))
                .extracting(r -> r.company().getName()).containsExactly("APPROVED");
    }

    @Test
    void outsideServiceRadius_isExcluded() {
        // bán kính 10 km; 0.1 độ vĩ ≈ 11,1 km
        assertThat(strategy.rank(QUERY, List.of(approved("Xa", 0.1), approved("Gần", 0.05)), 5))
                .extracting(r -> r.company().getName()).containsExactly("Gần");
    }

    @Test
    void missingService_inactiveService_orWrongVehicleType_isExcluded() {
        Company noService = company("Không có dịch vụ", 0.01, CompanyStatus.APPROVED);
        Company inactive = company("Dịch vụ tắt", 0.01, CompanyStatus.APPROVED);
        Company carOnly = company("Chỉ ô tô", 0.01, CompanyStatus.APPROVED);
        Company otherService = company("Chỉ kéo xe", 0.01, CompanyStatus.APPROVED);
        List<MatchCandidate> candidates = List.of(
                new MatchCandidate(noService, null, true),
                new MatchCandidate(inactive, new OfferedService(inactive, TIRE_REPAIR, MOTORBIKE, 50_000, 5000, false),
                        true),
                new MatchCandidate(carOnly, new OfferedService(carOnly, TIRE_REPAIR, CAR, 50_000, 5000, true), true),
                new MatchCandidate(otherService,
                        new OfferedService(otherService, TOWING, MOTORBIKE, 50_000, 5000, true), true));

        assertThat(strategy.rank(QUERY, candidates, 5)).isEmpty();
    }

    @Test
    void noAvailableVehicle_isExcluded() {
        Company company = company("Mọi xe bận", 0.01, CompanyStatus.APPROVED);
        MatchCandidate allBusy = new MatchCandidate(company,
                new OfferedService(company, TIRE_REPAIR, MOTORBIKE, 50_000, 5000, true), false);

        assertThat(strategy.isEligible(allBusy, QUERY)).isFalse();
        assertThat(strategy.quote(allBusy, QUERY)).isEmpty();
        assertThat(strategy.rank(QUERY, List.of(allBusy), 5)).isEmpty();
    }

    @Test
    void nobodyEligible_returnsEmptyList() {
        assertThat(strategy.rank(QUERY, List.of(), 5)).isEmpty();
    }

    // ---- Báo giá ----

    @Test
    void quote_usesRoundedDistanceForPriceAndEta() {
        MatchResult result = strategy.quote(candidate(company("C", 0.0333, CompanyStatus.APPROVED), 45_000), QUERY)
                .orElseThrow();

        assertThat(result.distanceKm()).isEqualTo(3.7);
        assertThat(result.estimatedPrice()).isEqualTo(64_000);   // 45 000 + 5 000 × 3,7 = 63 500 → 64 000
        assertThat(result.etaMinutes()).isEqualTo(14);
    }

    // ---- Xếp hạng ----

    @Test
    void sameRatingAndPrice_closerRanksFirst_withReasons() {
        List<MatchResult> ranked = strategy.rank(QUERY,
                List.of(approved("Xa", 0.05), approved("Gần", 0.01), approved("Vừa", 0.03)), 5);

        assertThat(ranked).extracting(r -> r.company().getName()).containsExactly("Gần", "Vừa", "Xa");
        assertThat(ranked.get(0).reasons()).first().isEqualTo("Gần nhất (1,1 km)");
        assertThat(ranked.get(2).reasons()).first().isEqualTo("Cách 5,6 km");
        assertThat(ranked.get(0).score()).isGreaterThan(ranked.get(1).score());
    }

    @Test
    void muchBetterRating_beatsSlightlyCloserCompany() {
        Company near = company("Gần, 2 sao", 0.02, CompanyStatus.APPROVED);
        near.updateRating(2.0, 10);
        Company slightlyFarther = company("Xa hơn chút, 5 sao", 0.025, CompanyStatus.APPROVED);
        slightlyFarther.updateRating(5.0, 10);

        List<MatchResult> ranked = strategy.rank(QUERY,
                List.of(candidate(near, 50_000), candidate(slightlyFarther, 50_000)), 5);

        assertThat(ranked).extracting(r -> r.company().getName())
                .containsExactly("Xa hơn chút, 5 sao", "Gần, 2 sao");
        assertThat(ranked.get(0).reasons()).contains("Đánh giá 5,0★ (10 lượt)");
    }

    @Test
    void unratedCompany_usesNeutralThreeStars() {
        Company unrated = company("Mới", 0.01, CompanyStatus.APPROVED);
        Company threeStars = company("Ba sao", 0.01, CompanyStatus.APPROVED);
        threeStars.updateRating(3.0, 4);

        List<MatchResult> ranked = strategy.rank(QUERY,
                List.of(candidate(unrated, 50_000), candidate(threeStars, 50_000)), 5);

        assertThat(ranked.get(0).score()).isEqualTo(ranked.get(1).score());
        assertThat(ranked).filteredOn(r -> r.company() == unrated).singleElement()
                .satisfies(r -> assertThat(r.reasons()).contains("Chưa có đánh giá"));
    }

    @Test
    void scoreFormula_matchesHandCalculation() {
        // A: 1,1 km, 50 000 + 5 000×1,1 = 55 500 → 56 000; B: 2,2 km, 80 000 + 11 000 = 91 000
        Company a = company("A", 0.01, CompanyStatus.APPROVED);
        Company b = company("B", 0.02, CompanyStatus.APPROVED);
        b.updateRating(4.5, 2);

        List<MatchResult> ranked = strategy.rank(QUERY, List.of(candidate(a, 50_000), candidate(b, 80_000)), 5);

        MatchResult ra = ranked.stream().filter(r -> r.company() == a).findFirst().orElseThrow();
        MatchResult rb = ranked.stream().filter(r -> r.company() == b).findFirst().orElseThrow();
        // A: 0.6·(1 − 1.1/2.2) + 0.3·(3/5) + 0.1·(1 − 56/91) ≈ 0.3 + 0.18 + 0.0385
        assertThat(ra.score()).isCloseTo(0.6 * 0.5 + 0.3 * 0.6 + 0.1 * (1 - 56_000.0 / 91_000), within());
        // B: 0.6·0 + 0.3·(4.5/5) + 0.1·0
        assertThat(rb.score()).isCloseTo(0.3 * 0.9, within());
        assertThat(ra.reasons()).containsExactly("Gần nhất (1,1 km)", "Chưa có đánh giá", "Giá thấp nhất danh sách");
    }

    @Test
    void singleCandidate_isItsOwnMax_soOnlyRatingCounts_andNoComparisonReasons() {
        List<MatchResult> ranked = strategy.rank(QUERY, List.of(approved("Duy nhất", 0.01)), 5);

        // d = dmax và giá = giámax → hai số hạng so sánh bằng 0; điểm chỉ còn phần đánh giá (3,0 trung lập)
        assertThat(ranked.get(0).score()).isCloseTo(0.3 * 0.6, within());
        assertThat(ranked.get(0).reasons()).containsExactly("Cách 1,1 km", "Chưa có đánh giá");
    }

    @Test
    void returnsAtMostLimit() {
        List<MatchCandidate> candidates = new ArrayList<>();
        for (int i = 1; i <= 7; i++) {
            candidates.add(approved("C" + i, 0.005 * i));
        }

        assertThat(strategy.rank(QUERY, candidates, 5)).hasSize(5)
                .extracting(r -> r.company().getName()).containsExactly("C1", "C2", "C3", "C4", "C5");
    }

    private static org.assertj.core.data.Offset<Double> within() {
        return org.assertj.core.data.Offset.offset(1e-9);
    }
}
