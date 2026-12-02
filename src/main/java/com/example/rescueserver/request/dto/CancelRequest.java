package com.example.rescueserver.request.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trimToNull;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Size;

/** Thân {@code POST /api/requests/{id}/cancel} (UC-14) — lý do không bắt buộc, ghi vào lịch sử trạng thái. */
public record CancelRequest(@Size(max = 255, message = ValidationMessages.NOTE) String reason) {

    public CancelRequest {
        reason = trimToNull(reason);
    }
}
