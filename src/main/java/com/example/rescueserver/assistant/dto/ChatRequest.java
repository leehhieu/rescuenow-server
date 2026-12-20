package com.example.rescueserver.assistant.dto;

import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * Thân {@code POST /api/assistant/chat} (UC-17): tối đa 10 tin nhắn gần nhất (tin cuối của người dùng), loại xe và
 * vị trí mẫu người dùng đã chọn (để ghép nối công ty).
 */
public record ChatRequest(
        @NotNull(message = ValidationMessages.CHAT_MESSAGES)
        @Size(min = 1, max = 10, message = ValidationMessages.CHAT_MESSAGES)
        List<@Valid @NotNull(message = ValidationMessages.CHAT_TEXT) ChatMessageDto> messages,

        @NotNull(message = ValidationMessages.VEHICLE_TYPE_REQUIRED) VehicleType vehicleType,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng) {
}
