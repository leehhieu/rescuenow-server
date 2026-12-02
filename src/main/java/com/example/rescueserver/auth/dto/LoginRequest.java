package com.example.rescueserver.auth.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Đăng nhập bằng SĐT + mật khẩu (UC-02). Mật khẩu chỉ cần có nhập — sai độ dài vẫn trả 401
 * {@code BAD_CREDENTIALS} như mọi mật khẩu sai khác.
 */
public record LoginRequest(
        @NotNull(message = ValidationMessages.PHONE)
        @Pattern(regexp = ValidationMessages.PHONE_REGEX, message = ValidationMessages.PHONE)
        String phone,

        @NotBlank(message = ValidationMessages.PASSWORD_REQUIRED)
        String password) {

    public LoginRequest {
        phone = trim(phone);
    }
}
