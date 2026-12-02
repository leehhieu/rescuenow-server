package com.example.rescueserver.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Đăng nhập bằng SĐT + mật khẩu (UC-02). Mật khẩu chỉ cần có nhập — sai độ dài vẫn trả 401
 * {@code BAD_CREDENTIALS} như mọi mật khẩu sai khác.
 */
public record LoginRequest(
        @NotNull(message = Messages.PHONE)
        @Pattern(regexp = Messages.PHONE_REGEX, message = Messages.PHONE)
        String phone,

        @NotBlank(message = Messages.PASSWORD_REQUIRED)
        String password) {

    public LoginRequest {
        phone = Messages.trim(phone);
    }
}
