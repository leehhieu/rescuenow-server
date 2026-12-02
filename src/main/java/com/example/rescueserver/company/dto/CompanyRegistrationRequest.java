package com.example.rescueserver.company.dto;

import com.example.rescueserver.auth.dto.RegisterRequest;
import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Đăng ký công ty (UC-01 COMPANY): tài khoản quản lý + hồ sơ công ty. Lỗi trả theo trường dạng {@code company.licenseNo}. */
public record CompanyRegistrationRequest(
        @NotNull(message = ValidationMessages.ACCOUNT_REQUIRED) @Valid RegisterRequest account,
        @NotNull(message = ValidationMessages.COMPANY_REQUIRED) @Valid CompanyInfoRequest company) {
}
