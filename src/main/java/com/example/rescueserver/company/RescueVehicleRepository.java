package com.example.rescueserver.company;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RescueVehicleRepository extends JpaRepository<RescueVehicle, Long> {

    List<RescueVehicle> findByCompanyIdOrderByPlateNoAsc(Long companyId);

    Optional<RescueVehicle> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByPlateNo(String plateNo);

    boolean existsByPlateNoAndIdNot(String plateNo, Long id);

    boolean existsByCompanyIdAndStatus(Long companyId, RescueVehicleStatus status);
}
