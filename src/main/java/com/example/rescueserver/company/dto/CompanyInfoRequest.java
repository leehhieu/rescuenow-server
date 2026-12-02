package com.example.rescueserver.company.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.validation.ValidationMessages;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Hồ sơ công ty khi đăng ký — mọi trường bắt buộc (BR-02). Quy tắc khớp Plan/02-api.md mục 3. */
public record CompanyInfoRequest(
        @NotNull(message = ValidationMessages.COMPANY_NAME)
        @Size(min = 3, max = 150, message = ValidationMessages.COMPANY_NAME)
        String name,

        @NotNull(message = ValidationMessages.LICENSE_NO)
        @Pattern(regexp = ValidationMessages.LICENSE_NO_REGEX, message = ValidationMessages.LICENSE_NO)
        String licenseNo,

        @NotNull(message = ValidationMessages.ADDRESS)
        @Size(min = 5, max = 255, message = ValidationMessages.ADDRESS)
        String address,

        @NotNull(message = ValidationMessages.COMPANY_PHONE)
        @Pattern(regexp = ValidationMessages.COMPANY_PHONE_REGEX, message = ValidationMessages.COMPANY_PHONE)
        String phone,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "8.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "23.5", message = ValidationMessages.COORDINATE)
        Double lat,

        @NotNull(message = ValidationMessages.COORDINATE)
        @DecimalMin(value = "102.0", message = ValidationMessages.COORDINATE)
        @DecimalMax(value = "110.0", message = ValidationMessages.COORDINATE)
        Double lng,

        @NotNull(message = ValidationMessages.SERVICE_RADIUS)
        @DecimalMin(value = "1", message = ValidationMessages.SERVICE_RADIUS)
        @DecimalMax(value = "50", message = ValidationMessages.SERVICE_RADIUS)
        Double serviceRadiusKm) {

    public CompanyInfoRequest {
        name = trim(name);
        licenseNo = trim(licenseNo);
        address = trim(address);
        phone = trim(phone);
    }
}
