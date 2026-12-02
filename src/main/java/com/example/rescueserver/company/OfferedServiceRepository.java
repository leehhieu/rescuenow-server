package com.example.rescueserver.company;

import java.util.List;
import java.util.Optional;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

import org.springframework.data.jpa.repository.JpaRepository;

public interface OfferedServiceRepository extends JpaRepository<OfferedService, Long> {

    List<OfferedService> findByCompanyIdOrderByServiceCodeAscVehicleTypeAsc(Long companyId);

    Optional<OfferedService> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndServiceCodeAndVehicleType(Long companyId, ServiceCode serviceCode,
                                                          VehicleType vehicleType);

    boolean existsByCompanyIdAndServiceCodeAndVehicleTypeAndIdNot(Long companyId, ServiceCode serviceCode,
                                                                  VehicleType vehicleType, Long id);
}
