package com.example.rescueserver.request.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;
import com.example.rescueserver.request.RescueRequest;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Thân {@code POST /api/requests} (UC-10). {@code category}, {@code urgency}, {@code serviceCode} là lựa chọn
 * <b>người dùng đã xác nhận</b> (có thể khác gợi ý AI). Không có trường khoảng cách / giá / ETA: server tự tính.
 * {@code classificationId} không bắt buộc (ADR-020); có mà không thuộc người dùng → 422 {@code CLASSIFICATION_INVALID}.
 */
public record CreateRescueRequest(
        Long classificationId,

        @NotNull(message = ValidationMessages.VEHICLE_TYPE_REQUIRED) VehicleType vehicleType,

        @NotNull(message = ValidationMessages.DESCRIPTION)
        @Size(min = 10, max = 1000, message = ValidationMessages.DESCRIPTION)
        String description,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng,

        @NotNull(message = ValidationMessages.ADDRESS)
        @Size(min = 5, max = 255, message = ValidationMessages.ADDRESS)
        String addressText,

        @NotNull(message = ValidationMessages.CATEGORY_REQUIRED) IncidentCategory category,

        @NotNull(message = ValidationMessages.URGENCY_REQUIRED) Urgency urgency,

        @NotNull(message = ValidationMessages.SERVICE_CODE_REQUIRED) ServiceCode serviceCode,

        @NotNull(message = ValidationMessages.COMPANY_SELECT_REQUIRED) Long companyId) {

    public CreateRescueRequest {
        description = trim(description);
        addressText = trim(addressText);
    }

    public RescueRequest.Incident toIncident() {
        return new RescueRequest.Incident(vehicleType, description, lat, lng, addressText, category, urgency,
                serviceCode);
    }
}
