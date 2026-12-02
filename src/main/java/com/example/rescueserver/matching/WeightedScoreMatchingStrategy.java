package com.example.rescueserver.matching;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.example.rescueserver.common.util.GeoUtils;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;

import org.springframework.stereotype.Component;

/**
 * Ghép nối bằng công thức minh bạch (SPEC mục AI, không phải hộp đen):
 * <pre>điểm = 0.6·(1 − d/dmax) + 0.3·(r/5) + 0.1·(1 − giá/giámax)</pre>
 * {@code dmax}, {@code giámax} lấy trong tập công ty đủ điều kiện (bằng 0 thì số hạng đó = 1); {@code r} = điểm đánh
 * giá trung bình, công ty chưa có đánh giá dùng 3.0 (trung lập) để không bị phạt. Điểm bằng nhau → gần hơn đứng trên.
 * Mỗi công ty kèm tối đa 3 lý do tiếng Việt để người dùng hiểu vì sao được gợi ý.
 */
@Component
public class WeightedScoreMatchingStrategy implements MatchingStrategy {

    static final double WEIGHT_DISTANCE = 0.6;
    static final double WEIGHT_RATING = 0.3;
    static final double WEIGHT_PRICE = 0.1;
    static final double NEUTRAL_RATING = 3.0;

    private static final Locale VI = Locale.forLanguageTag("vi-VN");

    private final EtaStrategy etaStrategy;
    private final PriceCalculator priceCalculator;

    public WeightedScoreMatchingStrategy(EtaStrategy etaStrategy, PriceCalculator priceCalculator) {
        this.etaStrategy = etaStrategy;
        this.priceCalculator = priceCalculator;
    }

    @Override
    public boolean isEligible(MatchCandidate candidate, MatchQuery query) {
        Company company = candidate.company();
        OfferedService service = candidate.service();
        return company.getStatus() == CompanyStatus.APPROVED
                && service != null
                && service.isActive()
                && service.getServiceCode() == query.serviceCode()
                && service.getVehicleType() == query.vehicleType()
                && rawDistanceKm(company, query) <= company.getServiceRadiusKm()
                && candidate.hasAvailableVehicle();
    }

    @Override
    public Optional<MatchResult> quote(MatchCandidate candidate, MatchQuery query) {
        if (!isEligible(candidate, query)) {
            return Optional.empty();
        }
        double distanceKm = GeoUtils.roundKm(rawDistanceKm(candidate.company(), query));
        OfferedService service = candidate.service();
        long price = priceCalculator.estimate(service.getBasePrice(), service.getPricePerKm(), distanceKm);
        return Optional.of(new MatchResult(candidate.company(), distanceKm, etaStrategy.etaMinutes(distanceKm), price,
                0, List.of()));
    }

    @Override
    public List<MatchResult> rank(MatchQuery query, List<MatchCandidate> candidates, int limit) {
        List<MatchResult> quoted = candidates.stream()
                .map(c -> quote(c, query))
                .flatMap(Optional::stream)
                .toList();
        if (quoted.isEmpty()) {
            return List.of();
        }
        double maxDistance = quoted.stream().mapToDouble(MatchResult::distanceKm).max().orElse(0);
        long maxPrice = quoted.stream().mapToLong(MatchResult::estimatedPrice).max().orElse(0);

        List<MatchResult> ranked = quoted.stream()
                .map(r -> r.withRanking(score(r, maxDistance, maxPrice), List.of()))
                .sorted(Comparator.comparingDouble(MatchResult::score).reversed()
                        .thenComparingDouble(MatchResult::distanceKm)
                        .thenComparing(r -> r.company().getId(), Comparator.nullsLast(Comparator.naturalOrder())))
                .limit(limit)
                .toList();

        double minDistance = ranked.stream().mapToDouble(MatchResult::distanceKm).min().orElse(0);
        long minPrice = ranked.stream().mapToLong(MatchResult::estimatedPrice).min().orElse(0);
        boolean compare = ranked.size() > 1;
        return ranked.stream()
                .map(r -> r.withRanking(r.score(), reasons(r, compare, minDistance, minPrice)))
                .toList();
    }

    static double score(MatchResult r, double maxDistance, long maxPrice) {
        double distanceTerm = maxDistance == 0 ? 1 : 1 - r.distanceKm() / maxDistance;
        double priceTerm = maxPrice == 0 ? 1 : 1 - (double) r.estimatedPrice() / maxPrice;
        return WEIGHT_DISTANCE * distanceTerm
                + WEIGHT_RATING * effectiveRating(r.company()) / 5
                + WEIGHT_PRICE * priceTerm;
    }

    static double effectiveRating(Company company) {
        return company.getRatingCount() > 0 ? company.getRatingAvg() : NEUTRAL_RATING;
    }

    /** Chỉ khen "gần nhất" / "giá thấp nhất" khi có ít nhất 2 công ty để so sánh. */
    private static List<String> reasons(MatchResult r, boolean compare, double minDistance, long minPrice) {
        List<String> reasons = new ArrayList<>(3);
        String km = String.format(VI, "%.1f", r.distanceKm());
        reasons.add(compare && r.distanceKm() == minDistance ? "Gần nhất (" + km + " km)" : "Cách " + km + " km");
        Company company = r.company();
        reasons.add(company.getRatingCount() > 0
                ? String.format(VI, "Đánh giá %.1f★ (%d lượt)", company.getRatingAvg(), company.getRatingCount())
                : "Chưa có đánh giá");
        if (compare && r.estimatedPrice() == minPrice) {
            reasons.add("Giá thấp nhất danh sách");
        }
        return reasons;
    }

    private static double rawDistanceKm(Company company, MatchQuery query) {
        return GeoUtils.distanceKm(company.getLat(), company.getLng(), query.lat(), query.lng());
    }
}
