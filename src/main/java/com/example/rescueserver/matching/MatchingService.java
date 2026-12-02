package com.example.rescueserver.matching;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyRepository;
import com.example.rescueserver.company.OfferedServiceRepository;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.company.RescueVehicleStatus;
import com.example.rescueserver.matching.dto.MatchDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Nạp dữ liệu từ CSDL thành {@link MatchCandidate} rồi giao cho {@link MatchingStrategy}. Tìm kiếm (UC-12) và kiểm
 * lại lúc tạo yêu cầu (UC-10) đi qua cùng một hàm BR-03 nên không thể lệch nhau.
 */
@Service
public class MatchingService {

    private final MatchingStrategy strategy;
    private final MatchingProperties properties;
    private final CompanyRepository companyRepository;
    private final OfferedServiceRepository serviceRepository;
    private final RescueVehicleRepository vehicleRepository;

    public MatchingService(MatchingStrategy strategy, MatchingProperties properties,
                           CompanyRepository companyRepository, OfferedServiceRepository serviceRepository,
                           RescueVehicleRepository vehicleRepository) {
        this.strategy = strategy;
        this.properties = properties;
        this.companyRepository = companyRepository;
        this.serviceRepository = serviceRepository;
        this.vehicleRepository = vehicleRepository;
    }

    @Transactional(readOnly = true)
    public List<MatchDto> search(MatchQuery query) {
        Set<Long> withAvailableVehicle = vehicleRepository.findCompanyIdsWithVehicleStatus(RescueVehicleStatus.AVAILABLE);
        List<MatchCandidate> candidates = serviceRepository.findForMatching(query.serviceCode(), query.vehicleType())
                .stream()
                .map(s -> new MatchCandidate(s.getCompany(), s, withAvailableVehicle.contains(s.getCompany().getId())))
                .toList();
        return strategy.rank(query, candidates, properties.topN()).stream().map(MatchDto::from).toList();
    }

    /** Báo giá của đúng công ty người dùng chọn, tính lại tại thời điểm tạo yêu cầu; rỗng nếu không còn thoả BR-03. */
    @Transactional(readOnly = true)
    public Optional<MatchResult> quote(Long companyId, MatchQuery query) {
        if (companyId == null) {
            return Optional.empty();
        }
        Optional<Company> company = companyRepository.findById(companyId);
        if (company.isEmpty()) {
            return Optional.empty();
        }
        MatchCandidate candidate = new MatchCandidate(company.get(),
                serviceRepository.findByCompanyIdAndServiceCodeAndVehicleType(companyId, query.serviceCode(),
                        query.vehicleType()).orElse(null),
                vehicleRepository.existsByCompanyIdAndStatus(companyId, RescueVehicleStatus.AVAILABLE));
        return strategy.quote(candidate, query);
    }
}
