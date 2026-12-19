package com.example.rescueserver.matching;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.common.util.GeoUtils;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.matching.dto.CompanyPublicDto;
import com.example.rescueserver.matching.dto.NearbyCompanyDto;
import com.example.rescueserver.matching.dto.NearbyParams;
import com.example.rescueserver.review.ReviewRepository;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Danh sách đội cứu hộ gần và hồ sơ công khai (UC-18, ADR-018). Khác ghép nối (UC-12): không bắt buộc dịch vụ, sắp
 * thuần theo khoảng cách và vẫn trả công ty chưa chọn được (ngoài bán kính / hết xe) ở cuối kèm cờ. Khoảng cách, ETA,
 * giá dự kiến tính bằng đúng {@link EtaStrategy} và {@link PriceCalculator} của ghép nối nên hai màn không lệch số.
 */
@Service
public class CompanyDirectoryService {

    static final int NEARBY_LIMIT = 50;
    static final int REVIEW_LIMIT = 5;

    private final CompanyRepository companyRepository;
    private final OfferedServiceRepository serviceRepository;
    private final RescueVehicleRepository vehicleRepository;
    private final ReviewRepository reviewRepository;
    private final EtaStrategy etaStrategy;
    private final PriceCalculator priceCalculator;

    public CompanyDirectoryService(CompanyRepository companyRepository, OfferedServiceRepository serviceRepository,
                                   RescueVehicleRepository vehicleRepository, ReviewRepository reviewRepository,
                                   EtaStrategy etaStrategy, PriceCalculator priceCalculator) {
        this.companyRepository = companyRepository;
        this.serviceRepository = serviceRepository;
        this.vehicleRepository = vehicleRepository;
        this.reviewRepository = reviewRepository;
        this.etaStrategy = etaStrategy;
        this.priceCalculator = priceCalculator;
    }

    @Transactional(readOnly = true)
    public List<NearbyCompanyDto> nearby(NearbyParams params) {
        Set<Long> withAvailableVehicle = vehicleRepository.findCompanyIdsWithVehicleStatus(RescueVehicleStatus.AVAILABLE);
        Map<Long, List<OfferedService>> servicesByCompany = serviceRepository
                .findActiveByCompanyStatus(CompanyStatus.APPROVED).stream()
                .collect(Collectors.groupingBy(s -> s.getCompany().getId()));
        boolean filtered = params.vehicleType() != null || params.serviceCode() != null;

        return companyRepository.findByStatusOrderByCreatedAtDesc(CompanyStatus.APPROVED).stream()
                .filter(c -> !filtered || servicesByCompany.getOrDefault(c.getId(), List.of()).stream()
                        .anyMatch(s -> matches(s, params)))
                .map(c -> toNearby(c, servicesByCompany.getOrDefault(c.getId(), List.of()),
                        withAvailableVehicle.contains(c.getId()), params.lat(), params.lng()))
                .sorted(Comparator.comparing((NearbyCompanyDto d) -> !(d.inRange() && d.hasAvailableVehicle()))
                        .thenComparingDouble(NearbyCompanyDto::distanceKm)
                        .thenComparing(NearbyCompanyDto::companyId))
                .limit(NEARBY_LIMIT)
                .toList();
    }

    @Transactional(readOnly = true)
    public CompanyPublicDto profile(Long companyId, double lat, double lng) {
        Company company = companyRepository.findById(companyId)
                .filter(c -> c.getStatus() == CompanyStatus.APPROVED)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        double distanceKm = roundedDistance(company, lat, lng);
        List<CompanyPublicDto.PriceDto> prices = serviceRepository
                .findByCompanyIdOrderByServiceCodeAscVehicleTypeAsc(companyId).stream()
                .filter(OfferedService::isActive)
                .map(s -> new CompanyPublicDto.PriceDto(s.getServiceCode(), s.getVehicleType(), s.getBasePrice(),
                        s.getPricePerKm(), priceCalculator.estimate(s.getBasePrice(), s.getPricePerKm(), distanceKm)))
                .toList();
        List<CompanyPublicDto.ReviewDto> reviews = reviewRepository
                .findVisibleForCompany(companyId, PageRequest.of(0, REVIEW_LIMIT)).stream()
                .map(r -> new CompanyPublicDto.ReviewDto(r.getRating(), r.getComment(), r.getCreatedAt()))
                .toList();
        return new CompanyPublicDto(company.getId(), company.getName(), company.getPhone(), company.getAddress(),
                company.getServiceRadiusKm(), distanceKm, etaStrategy.etaMinutes(distanceKm),
                roundRating(company.getRatingAvg()), company.getRatingCount(), inRange(company, lat, lng),
                vehicleRepository.existsByCompanyIdAndStatus(companyId, RescueVehicleStatus.AVAILABLE),
                prices, reviews);
    }

    private static boolean matches(OfferedService s, NearbyParams params) {
        return (params.vehicleType() == null || s.getVehicleType() == params.vehicleType())
                && (params.serviceCode() == null || s.getServiceCode() == params.serviceCode());
    }

    private NearbyCompanyDto toNearby(Company c, List<OfferedService> services, boolean hasAvailableVehicle,
                                      double lat, double lng) {
        double distanceKm = roundedDistance(c, lat, lng);
        return new NearbyCompanyDto(c.getId(), c.getName(), c.getPhone(), c.getAddress(), distanceKm,
                etaStrategy.etaMinutes(distanceKm), roundRating(c.getRatingAvg()), c.getRatingCount(),
                services.stream().map(OfferedService::getServiceCode).distinct().sorted().toList(),
                services.stream().map(OfferedService::getVehicleType).distinct().sorted().toList(),
                inRange(c, lat, lng), hasAvailableVehicle);
    }

    /** Cùng phép so như BR-03 trong {@link WeightedScoreMatchingStrategy}: khoảng cách chưa làm tròn ≤ bán kính. */
    private static boolean inRange(Company c, double lat, double lng) {
        return GeoUtils.distanceKm(c.getLat(), c.getLng(), lat, lng) <= c.getServiceRadiusKm();
    }

    private static double roundedDistance(Company c, double lat, double lng) {
        return GeoUtils.roundKm(GeoUtils.distanceKm(c.getLat(), c.getLng(), lat, lng));
    }

    private static double roundRating(double rating) {
        return Math.round(rating * 10) / 10.0;
    }
}
