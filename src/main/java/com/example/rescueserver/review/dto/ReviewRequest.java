package com.example.rescueserver.review.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trimToNull;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Thân {@code POST /api/requests/{id}/review} (UC-15, BR-08): 1–5 sao, bình luận ≤ 500 ký tự, không bắt buộc. */
public record ReviewRequest(
        @NotNull(message = ValidationMessages.RATING)
        @Min(value = 1, message = ValidationMessages.RATING)
        @Max(value = 5, message = ValidationMessages.RATING)
        Integer rating,

        @Size(max = 500, message = ValidationMessages.COMMENT) String comment) {

    public ReviewRequest {
        comment = trimToNull(comment);
    }
}
