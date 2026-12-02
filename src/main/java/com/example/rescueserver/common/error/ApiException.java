package com.example.rescueserver.common.error;

import java.util.Map;

/** Lỗi nghiệp vụ có mã; {@link GlobalExceptionHandler} chuyển thành {@link ErrorResponse}. */
public class ApiException extends RuntimeException {

    private final ErrorCode code;
    private final Map<String, String> details;

    public ApiException(ErrorCode code) {
        this(code, null, null);
    }

    public ApiException(ErrorCode code, String message) {
        this(code, message, null);
    }

    public ApiException(ErrorCode code, String message, Map<String, String> details) {
        super(message != null ? message : code.defaultMessage());
        this.code = code;
        this.details = details;
    }

    public ErrorCode code() {
        return code;
    }

    public Map<String, String> details() {
        return details;
    }
}
