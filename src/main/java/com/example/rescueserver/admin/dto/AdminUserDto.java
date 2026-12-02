package com.example.rescueserver.admin.dto;

import java.time.Instant;

import com.example.rescueserver.user.AccountStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

public record AdminUserDto(Long id, String fullName, String phone, String email, Role role, AccountStatus status,
                           Instant createdAt, String companyName) {

    public static AdminUserDto from(User u) {
        return new AdminUserDto(u.getId(), u.getFullName(), u.getPhone(), u.getEmail(), u.getRole(), u.getStatus(),
                u.getCreatedAt(), u.getCompany() == null ? null : u.getCompany().getName());
    }
}
