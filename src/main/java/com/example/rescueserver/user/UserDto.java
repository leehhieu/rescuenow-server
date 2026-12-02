package com.example.rescueserver.user;

/**
 * Thông tin tài khoản trả cho app (Plan/02-api.md mục 5.2). Ba trường {@code company*} là {@code null} với
 * USER/ADMIN; với COMPANY được điền từ P3.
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
        String companyStatus,
        String companyStatusNote) {

    public static UserDto from(User user) {
        return new UserDto(user.getId(), user.getFullName(), user.getPhone(), user.getEmail(),
                user.getRole(), user.getStatus(), null, null, null, null);
    }
}
