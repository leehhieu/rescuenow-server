package com.example.rescueserver.company;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.dto.OfferedServiceDto;
import com.example.rescueserver.company.dto.OfferedServiceRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** UC-30: bảng giá dịch vụ của công ty. Chỉ thao tác dòng của công ty mình — của công ty khác coi như không có (404). */
@Service
public class PriceListService {

    private static final String DUPLICATE_MESSAGE = "Công ty đã có dịch vụ này cho loại xe đã chọn";

    private final CompanyAccess companyAccess;
    private final OfferedServiceRepository serviceRepository;

    public PriceListService(CompanyAccess companyAccess, OfferedServiceRepository serviceRepository) {
        this.companyAccess = companyAccess;
        this.serviceRepository = serviceRepository;
    }

    @Transactional(readOnly = true)
    public List<OfferedServiceDto> list(CurrentUser user) {
        Company company = companyAccess.currentCompany(user);
        return serviceRepository.findByCompanyIdOrderByServiceCodeAscVehicleTypeAsc(company.getId()).stream()
                .map(OfferedServiceDto::from).toList();
    }

    @Transactional
    public OfferedServiceDto create(CurrentUser user, OfferedServiceRequest request) {
        Company company = companyAccess.currentCompany(user);
        if (serviceRepository.existsByCompanyIdAndServiceCodeAndVehicleType(
                company.getId(), request.serviceCode(), request.vehicleType())) {
            throw new ApiException(ErrorCode.DUPLICATE, DUPLICATE_MESSAGE);
        }
        OfferedService service = new OfferedService(company, request.serviceCode(), request.vehicleType(),
                request.basePrice(), request.pricePerKm(), request.activeOrDefault());
        return OfferedServiceDto.from(serviceRepository.save(service));
    }

    @Transactional
    public OfferedServiceDto update(CurrentUser user, Long id, OfferedServiceRequest request) {
        Company company = companyAccess.currentCompany(user);
        OfferedService service = findOwn(company, id);
        if (serviceRepository.existsByCompanyIdAndServiceCodeAndVehicleTypeAndIdNot(
                company.getId(), request.serviceCode(), request.vehicleType(), id)) {
            throw new ApiException(ErrorCode.DUPLICATE, DUPLICATE_MESSAGE);
        }
        service.update(request.serviceCode(), request.vehicleType(), request.basePrice(), request.pricePerKm(),
                request.activeOrDefault());
        return OfferedServiceDto.from(service);
    }

    @Transactional
    public void delete(CurrentUser user, Long id) {
        Company company = companyAccess.currentCompany(user);
        serviceRepository.delete(findOwn(company, id));
    }

    private OfferedService findOwn(Company company, Long id) {
        return serviceRepository.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy dịch vụ"));
    }
}
