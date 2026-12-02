package com.example.rescueserver.company.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;
import static com.example.rescueserver.common.validation.ValidationMessages.trimToNull;

import java.util.Locale;

import com.example.rescueserver.common.validation.ValidationMessages;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.company.RescueVehicleStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Thêm / sửa xe cứu hộ (UC-31). Biển số được viết hoa trước khi kiểm và lưu ("29c-123.45" → "29C-123.45").
 * {@code status} bỏ trống = AVAILABLE; gửi BUSY bị từ chối 400 (chỉ hệ thống đặt BUSY).
 */
public record VehicleRequest(
        @NotNull(message = ValidationMessages.PLATE_NO)
        @Pattern(regexp = ValidationMessages.PLATE_NO_REGEX, message = ValidationMessages.PLATE_NO)
        String plateNo,

        @NotNull(message = ValidationMessages.VEHICLE_KIND_REQUIRED) RescueVehicleKind vehicleKind,

        @Size(max = 255, message = ValidationMessages.EQUIPMENT) String equipment,

        RescueVehicleStatus status) {

    public VehicleRequest {
        plateNo = plateNo == null ? null : trim(plateNo).toUpperCase(Locale.ROOT);
        equipment = trimToNull(equipment);
    }
}
