package com.example.rescueserver.matching.dto;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * Tham số truy vấn của {@code GET /api/matching/nearby} (UC-18). {@code vehicleType}, {@code serviceCode} tuỳ chọn:
 * có thì chỉ giữ công ty có dòng bảng giá đang bật khớp lọc.
 */
public record NearbyParams(
        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng,

        VehicleType vehicleType,

        ServiceCode serviceCode) {
}
