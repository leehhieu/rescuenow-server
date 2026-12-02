package com.example.rescueserver.ai.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Thân {@code POST /api/requests/classify} (UC-11). Mô tả được trim trước khi kiểm độ dài. */
public record ClassifyRequest(
        @NotNull(message = ValidationMessages.DESCRIPTION)
        @Size(min = 10, max = 1000, message = ValidationMessages.DESCRIPTION)
        String description,

        @NotNull(message = ValidationMessages.VEHICLE_TYPE_REQUIRED) VehicleType vehicleType) {

    public ClassifyRequest {
        description = trim(description);
    }
}
