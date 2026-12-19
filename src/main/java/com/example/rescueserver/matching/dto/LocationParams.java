package com.example.rescueserver.matching.dto;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/** Tham số truy vấn {@code ?lat=&lng=} của hồ sơ công ty công khai (UC-18); cùng miền toạ độ với mục 3 Plan/02. */
public record LocationParams(
        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng) {
}
