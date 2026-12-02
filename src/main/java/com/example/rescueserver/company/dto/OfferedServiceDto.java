package com.example.rescueserver.company.dto;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.OfferedService;

public record OfferedServiceDto(Long id, ServiceCode serviceCode, VehicleType vehicleType, long basePrice,
                                long pricePerKm, boolean active) {

    public static OfferedServiceDto from(OfferedService s) {
        return new OfferedServiceDto(s.getId(), s.getServiceCode(), s.getVehicleType(), s.getBasePrice(),
                s.getPricePerKm(), s.isActive());
    }
}
