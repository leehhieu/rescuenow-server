package com.example.rescueserver.company;

import java.util.List;
import java.util.Optional;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OfferedServiceRepository extends JpaRepository<OfferedService, Long> {

    List<OfferedService> findByCompanyIdOrderByServiceCodeAscVehicleTypeAsc(Long companyId);

    Optional<OfferedService> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndServiceCodeAndVehicleType(Long companyId, ServiceCode serviceCode,
                                                          VehicleType vehicleType);

    boolean existsByCompanyIdAndServiceCodeAndVehicleTypeAndIdNot(Long companyId, ServiceCode serviceCode,
                                                                  VehicleType vehicleType, Long id);

    Optional<OfferedService> findByCompanyIdAndServiceCodeAndVehicleType(Long companyId, ServiceCode serviceCode,
                                                                        VehicleType vehicleType);

    /** Mọi dòng bảng giá cho (dịch vụ, loại xe), kèm công ty — đầu vào của ghép nối (lọc BR-03 ở strategy). */
    @Query("select s from OfferedService s join fetch s.company where s.serviceCode = :code and s.vehicleType = :type")
    List<OfferedService> findForMatching(@Param("code") ServiceCode code, @Param("type") VehicleType type);

    /** Các dòng bảng giá đang bật của công ty ở trạng thái cho trước — danh sách đội cứu hộ gần (UC-18). */
    @Query("select s from OfferedService s join fetch s.company c where s.active = true and c.status = :status")
    List<OfferedService> findActiveByCompanyStatus(@Param("status") CompanyStatus status);
}
