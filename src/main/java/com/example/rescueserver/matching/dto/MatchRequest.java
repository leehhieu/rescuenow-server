package com.example.rescueserver.matching.dto;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;
import com.example.rescueserver.matching.MatchQuery;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** Thân {@code POST /api/matching/search} (UC-12). */
public record MatchRequest(
        @NotNull(message = ValidationMessages.SERVICE_CODE_REQUIRED) ServiceCode serviceCode,

        @NotNull(message = ValidationMessages.VEHICLE_TYPE_REQUIRED) VehicleType vehicleType,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng) {

    public MatchQuery toQuery() {
        return new MatchQuery(serviceCode, vehicleType, lat, lng);
    }
}
