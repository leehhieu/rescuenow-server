package com.example.rescueserver.user;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.example.rescueserver.company.Company;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Tài khoản đăng nhập (bảng {@code users}, Plan/01-du-lieu.md mục 3.1). Định danh đăng nhập là SĐT (ADR-012).
 * {@code company} có khi và chỉ khi {@code role = COMPANY} (1 công ty – 1 tài khoản).
 *
 * <p>Enum lưu dạng VARCHAR (không dùng kiểu ENUM gốc của MySQL) để thêm giá trị mới không phải sửa cột.
 */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "full_name", nullable = false, length = 100)
    private String fullName;

    @Column(nullable = false, unique = true, length = 10)
    private String phone;

    @Column(unique = true, length = 100)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Role role;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private AccountStatus status = AccountStatus.ACTIVE;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id", unique = true)
    private Company company;

    protected User() {
        // cho JPA
    }

    public User(String fullName, String phone, String email, String passwordHash, Role role, Instant createdAt) {
        this.fullName = fullName;
        this.phone = phone;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.createdAt = createdAt;
    }

    /** Tài khoản quản lý công ty (role COMPANY), tạo cùng công ty khi đăng ký. */
    public static User companyAccount(String fullName, String phone, String email, String passwordHash,
                                      Company company, Instant createdAt) {
        User user = new User(fullName, phone, email, passwordHash, Role.COMPANY, createdAt);
        user.company = company;
        return user;
    }

    public boolean isLocked() {
        return status == AccountStatus.LOCKED;
    }

    public void lock() {
        this.status = AccountStatus.LOCKED;
    }

    public void unlock() {
        this.status = AccountStatus.ACTIVE;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public AccountStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Company getCompany() {
        return company;
    }
}
