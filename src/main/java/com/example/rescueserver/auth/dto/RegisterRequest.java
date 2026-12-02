package com.example.rescueserver.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Đăng ký tài khoản USER (UC-01). Quy tắc và thông báo khớp Plan/02-api.md mục 3. Chuỗi được trim ngay khi
 * tạo record (trước khi validate); email rỗng coi như không nhập. Mật khẩu giữ nguyên.
 */
public record RegisterRequest(
        @NotNull(message = Messages.FULL_NAME)
        @Size(min = 2, max = 100, message = Messages.FULL_NAME)
        String fullName,

        @NotNull(message = Messages.PHONE)
        @Pattern(regexp = Messages.PHONE_REGEX, message = Messages.PHONE)
        String phone,

        @Email(message = Messages.EMAIL)
        @Size(max = 100, message = Messages.EMAIL)
        String email,

        @NotNull(message = Messages.PASSWORD)
        @Size(min = 6, max = 64, message = Messages.PASSWORD)
        String password) {

    public RegisterRequest {
        fullName = Messages.trim(fullName);
        phone = Messages.trim(phone);
        email = Messages.trimToNull(email);
    }
}
