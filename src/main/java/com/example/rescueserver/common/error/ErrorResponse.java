package com.example.rescueserver.common.error;

import java.util.Map;

/** Dạng lỗi duy nhất của API: {@code {code, message, details}}; {@code details} chỉ có khi lỗi validate. */
public record ErrorResponse(ErrorCode code, String message, Map<String, String> details) {

    public static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code, code.defaultMessage(), null);
    }
}
