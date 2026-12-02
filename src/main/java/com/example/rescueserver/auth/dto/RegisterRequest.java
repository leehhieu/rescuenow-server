package com.example.rescueserver.auth.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;
import static com.example.rescueserver.common.validation.ValidationMessages.trimToNull;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Đăng ký tài khoản USER (UC-01). Quy tắc và thông báo khớp Plan/02-api.md mục 3. Chuỗi được trim ngay khi
 * tạo record (trước khi validate); email rỗng coi như không nhập. Mật khẩu giữ nguyên.
 */
public record RegisterRequest(
        @NotNull(message = ValidationMessages.FULL_NAME)
        @Size(min = 2, max = 100, message = ValidationMessages.FULL_NAME)
        String fullName,

        @NotNull(message = ValidationMessages.PHONE)
        @Pattern(regexp = ValidationMessages.PHONE_REGEX, message = ValidationMessages.PHONE)
        String phone,

        @Email(message = ValidationMessages.EMAIL)
        @Size(max = 100, message = ValidationMessages.EMAIL)
        String email,

        @NotNull(message = ValidationMessages.PASSWORD)
        @Size(min = 6, max = 64, message = ValidationMessages.PASSWORD)
        String password) {

    public RegisterRequest {
        fullName = trim(fullName);
        phone = trim(phone);
        email = trimToNull(email);
    }
}
