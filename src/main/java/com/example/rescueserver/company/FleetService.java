package com.example.rescueserver.company;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.dto.VehicleDto;
import com.example.rescueserver.company.dto.VehicleRequest;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-31: đội xe cứu hộ của công ty. Biển số duy nhất toàn hệ thống. Xe đang {@code BUSY} không sửa / xoá được; xe
 * đã xuất hiện trong yêu cầu cứu hộ không xoá được (409 {@code RESOURCE_IN_USE}) — chuyển sang Bảo trì thay thế.
 */
@Service
public class FleetService {

    private static final String DUPLICATE_MESSAGE = "Biển số đã được đăng ký";

    private final CompanyAccess companyAccess;
    private final RescueVehicleRepository vehicleRepository;

    public FleetService(CompanyAccess companyAccess, RescueVehicleRepository vehicleRepository) {
        this.companyAccess = companyAccess;
        this.vehicleRepository = vehicleRepository;
    }

    @Transactional(readOnly = true)
    public List<VehicleDto> list(CurrentUser user) {
        Company company = companyAccess.currentCompany(user);
        return vehicleRepository.findByCompanyIdOrderByPlateNoAsc(company.getId()).stream()
                .map(VehicleDto::from).toList();
    }

    @Transactional
    public VehicleDto create(CurrentUser user, VehicleRequest request) {
        Company company = companyAccess.currentCompany(user);
        // Tạo entity trước để BUSY bị từ chối (400) trước cả khi kiểm trùng biển số
        RescueVehicle vehicle = new RescueVehicle(company, request.plateNo(), request.vehicleKind(),
                request.equipment(), request.status());
        if (vehicleRepository.existsByPlateNo(request.plateNo())) {
            throw new ApiException(ErrorCode.DUPLICATE, DUPLICATE_MESSAGE);
        }
        return VehicleDto.from(vehicleRepository.save(vehicle));
    }

    @Transactional
    public VehicleDto update(CurrentUser user, Long id, VehicleRequest request) {
        Company company = companyAccess.currentCompany(user);
        RescueVehicle vehicle = findOwn(company, id);
        vehicle.requireNotBusy();
        if (vehicleRepository.existsByPlateNoAndIdNot(request.plateNo(), id)) {
            throw new ApiException(ErrorCode.DUPLICATE, DUPLICATE_MESSAGE);
        }
        vehicle.updateDetails(request.plateNo(), request.vehicleKind(), request.equipment(), request.status());
        return VehicleDto.from(vehicle);
    }

    @Transactional
    public void delete(CurrentUser user, Long id) {
        Company company = companyAccess.currentCompany(user);
        RescueVehicle vehicle = findOwn(company, id);
        vehicle.requireNotBusy();
        if (vehicleRepository.isUsedInRequests(id)) {
            throw new ApiException(ErrorCode.RESOURCE_IN_USE,
                    "Xe đã có lịch sử cứu hộ, hãy chuyển sang Bảo trì thay vì xoá");
        }
        vehicleRepository.delete(vehicle);
    }

    private RescueVehicle findOwn(Company company, Long id) {
        return vehicleRepository.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy xe cứu hộ"));
    }
}
