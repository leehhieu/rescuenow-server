package com.example.rescueserver.admin.dto;

import java.time.Instant;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.user.User;

/** Các trường của {@code CompanyProfileDto} + thời điểm đăng ký + tài khoản quản lý (Plan/02-api.md mục 5.5). */
public record AdminCompanyDto(
        Long id,
        String name,
        String licenseNo,
        String address,
        String phone,
        double lat,
        double lng,
        double serviceRadiusKm,
        CompanyStatus status,
        String statusNote,
        double ratingAvg,
        int ratingCount,
        Instant createdAt,
        String accountName,
        String accountPhone) {

    public static AdminCompanyDto from(Company c, User account) {
        return new AdminCompanyDto(c.getId(), c.getName(), c.getLicenseNo(), c.getAddress(), c.getPhone(),
                c.getLat(), c.getLng(), c.getServiceRadiusKm(), c.getStatus(), c.getStatusNote(),
                Math.round(c.getRatingAvg() * 10) / 10.0, c.getRatingCount(), c.getCreatedAt(),
                account == null ? null : account.getFullName(),
                account == null ? null : account.getPhone());
    }
}
