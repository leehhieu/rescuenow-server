package com.example.rescueserver.user;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyStatus;

/**
 * Thông tin tài khoản trả cho app (Plan/02-api.md mục 5.2). Các trường {@code company*} là {@code null} với
 * USER/ADMIN. Gọi {@link #from} trong transaction vì {@code company} nạp lười.
 */
public record UserDto(
        Long id,
        String fullName,
        String phone,
        String email,
        Role role,
        AccountStatus status,
        Long companyId,
        String companyName,
        CompanyStatus companyStatus,
        String companyStatusNote) {

    public static UserDto from(User user) {
        Company company = user.getCompany();
        return new UserDto(user.getId(), user.getFullName(), user.getPhone(), user.getEmail(),
                user.getRole(), user.getStatus(),
                company == null ? null : company.getId(),
                company == null ? null : company.getName(),
                company == null ? null : company.getStatus(),
                company == null ? null : company.getStatusNote());
    }
}
