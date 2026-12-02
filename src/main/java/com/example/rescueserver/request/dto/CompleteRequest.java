package com.example.rescueserver.request.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trimToNull;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Thân {@code POST /api/company/requests/{id}/complete} (UC-24): giá cuối (tiền mặt, chỉ ghi nhận) và ghi chú. */
public record CompleteRequest(
        @NotNull(message = ValidationMessages.FINAL_PRICE)
        @Min(value = 0, message = ValidationMessages.FINAL_PRICE)
        @Max(value = 50_000_000, message = ValidationMessages.FINAL_PRICE)
        Long finalPrice,

        @Size(max = 255, message = ValidationMessages.NOTE) String note) {

    public CompleteRequest {
        note = trimToNull(note);
    }
}
