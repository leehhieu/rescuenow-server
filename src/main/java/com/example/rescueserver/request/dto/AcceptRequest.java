package com.example.rescueserver.request.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Thân {@code POST /api/company/requests/{id}/accept} (UC-22). {@code etaMinutes} bỏ trống → dùng ETA gợi ý. */
public record AcceptRequest(
        @NotNull(message = ValidationMessages.VEHICLE_SELECT_REQUIRED) Long vehicleId,

        @NotNull(message = ValidationMessages.STAFF_NAME)
        @Size(min = 2, max = 100, message = ValidationMessages.STAFF_NAME)
        String staffName,

        @Min(value = 1, message = ValidationMessages.ETA_MINUTES)
        @Max(value = 180, message = ValidationMessages.ETA_MINUTES)
        Integer etaMinutes) {

    public AcceptRequest {
        staffName = trim(staffName);
    }
}
