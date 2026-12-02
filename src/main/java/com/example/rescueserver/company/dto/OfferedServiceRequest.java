package com.example.rescueserver.company.dto;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Thêm / sửa một dòng bảng giá (UC-30). {@code active} bỏ trống = bật. */
public record OfferedServiceRequest(
        @NotNull(message = ValidationMessages.SERVICE_CODE_REQUIRED) ServiceCode serviceCode,
        @NotNull(message = ValidationMessages.VEHICLE_TYPE_REQUIRED) VehicleType vehicleType,

        @NotNull(message = ValidationMessages.BASE_PRICE)
        @Min(value = 0, message = ValidationMessages.BASE_PRICE)
        @Max(value = 10_000_000, message = ValidationMessages.BASE_PRICE)
        Long basePrice,

        @NotNull(message = ValidationMessages.PRICE_PER_KM)
        @Min(value = 0, message = ValidationMessages.PRICE_PER_KM)
        @Max(value = 1_000_000, message = ValidationMessages.PRICE_PER_KM)
        Long pricePerKm,

        Boolean active) {

    public boolean activeOrDefault() {
        return active == null || active;
    }
}
