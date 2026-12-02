package com.example.rescueserver.company;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RescueVehicleRepository extends JpaRepository<RescueVehicle, Long> {

    List<RescueVehicle> findByCompanyIdOrderByPlateNoAsc(Long companyId);

    Optional<RescueVehicle> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByPlateNo(String plateNo);

    boolean existsByPlateNoAndIdNot(String plateNo, Long id);

    boolean existsByCompanyIdAndStatus(Long companyId, RescueVehicleStatus status);

    /** Công ty có ít nhất một xe ở trạng thái cho trước (ghép nối dùng {@code AVAILABLE}, BR-03). */
    @Query("select distinct v.company.id from RescueVehicle v where v.status = :status")
    Set<Long> findCompanyIdsWithVehicleStatus(@Param("status") RescueVehicleStatus status);

    /**
     * Xe đã từng được điều cho một yêu cầu cứu hộ — khi đó không xoá được (giữ lịch sử). Viết bằng JPQL theo tên
     * entity để package {@code company} không phải import package {@code request}.
     */
    @Query("select count(r) > 0 from RescueRequest r where r.vehicle.id = :vehicleId")
    boolean isUsedInRequests(@Param("vehicleId") Long vehicleId);
}
