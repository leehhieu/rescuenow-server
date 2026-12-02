package com.example.rescueserver.admin.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Lý do khi admin từ chối / tạm khoá công ty — bắt buộc để công ty biết vì sao. */
public record AdminNoteRequest(
        @NotNull(message = ValidationMessages.ADMIN_NOTE)
        @Size(min = 5, max = 255, message = ValidationMessages.ADMIN_NOTE)
        String note) {

    public AdminNoteRequest {
        note = trim(note);
    }
}
