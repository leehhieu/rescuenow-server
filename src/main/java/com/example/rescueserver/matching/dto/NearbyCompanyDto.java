package com.example.rescueserver.matching.dto;

import java.util.List;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

/**
 * Một dòng danh sách đội cứu hộ gần (UC-18, Plan/02-api.md mục 5.3). {@code inRange} và {@code hasAvailableVehicle}
 * cho người dùng thấy vì sao một công ty hiện tại không chọn được (BR-03), thay vì ẩn đi.
 */
public record NearbyCompanyDto(
        Long companyId,
        String companyName,
        String companyPhone,
        String address,
        double distanceKm,
        int etaMinutes,
        double ratingAvg,
        int ratingCount,
        List<ServiceCode> services,
        List<VehicleType> vehicleTypes,
        boolean inRange,
        boolean hasAvailableVehicle) {
}
