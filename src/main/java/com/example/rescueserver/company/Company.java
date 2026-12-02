package com.example.rescueserver.company;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Công ty cứu hộ (bảng {@code companies}, Plan/01-du-lieu.md mục 3.2).
 *
 * <p>BR-01: trạng thái chỉ đổi qua {@link #approve()}, {@link #reject(String)}, {@link #suspend(String)},
 * {@link #reactivate()} — mỗi hàm kiểm trạng thái nguồn, sai thì ném {@code INVALID_STATE_TRANSITION}. Không có setter
 * {@code status} và không có xoá công ty. Mã số doanh nghiệp không sửa được sau khi đăng ký.
 */
@Entity
@Table(name = "companies", indexes = @Index(name = "idx_companies_status", columnList = "status"))
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "license_no", nullable = false, unique = true, length = 14)
    private String licenseNo;

    @Column(nullable = false, length = 255)
    private String address;

    @Column(nullable = false, length = 11)
    private String phone;

    @Column(nullable = false)
    private double lat;

    @Column(nullable = false)
    private double lng;

    @Column(name = "service_radius_km", nullable = false)
    private double serviceRadiusKm;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 12)
    private CompanyStatus status = CompanyStatus.PENDING;

    @Column(name = "status_note", length = 255)
    private String statusNote;

    /** Khử chuẩn hoá có chủ đích: suy ra từ {@code reviews}, giữ lại để xếp hạng ghép nối không phải tính lại. */
    @Column(name = "rating_avg", nullable = false)
    private double ratingAvg;

    @Column(name = "rating_count", nullable = false)
    private int ratingCount;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Company() {
        // cho JPA
    }

    public Company(String name, String licenseNo, String address, String phone, double lat, double lng,
                   double serviceRadiusKm, Instant createdAt) {
        this.licenseNo = licenseNo;
        this.createdAt = createdAt;
        updateProfile(name, address, phone, lat, lng, serviceRadiusKm);
    }

    public void updateProfile(String name, String address, String phone, double lat, double lng,
                              double serviceRadiusKm) {
        this.name = name;
        this.address = address;
        this.phone = phone;
        this.lat = lat;
        this.lng = lng;
        this.serviceRadiusKm = serviceRadiusKm;
    }

    // ---- BR-01: vòng đời trạng thái ----

    public void approve() {
        requireStatus(CompanyStatus.PENDING, "Chỉ duyệt được công ty đang chờ duyệt");
        this.status = CompanyStatus.APPROVED;
        this.statusNote = null;
    }

    public void reject(String note) {
        requireStatus(CompanyStatus.PENDING, "Chỉ từ chối được công ty đang chờ duyệt");
        this.status = CompanyStatus.REJECTED;
        this.statusNote = note;
    }

    public void suspend(String note) {
        requireStatus(CompanyStatus.APPROVED, "Chỉ tạm khoá được công ty đang hoạt động");
        this.status = CompanyStatus.SUSPENDED;
        this.statusNote = note;
    }

    public void reactivate() {
        requireStatus(CompanyStatus.SUSPENDED, "Chỉ mở lại được công ty đang bị tạm khoá");
        this.status = CompanyStatus.APPROVED;
        this.statusNote = null;
    }

    /**
     * Ghi lại điểm trung bình và số lượt đánh giá (chỉ tính đánh giá không bị ẩn). Chỉ {@code ReviewService} gọi, trong
     * cùng transaction với lần tạo / ẩn / hiện đánh giá — khử chuẩn hoá có chủ đích (Plan/01-du-lieu.md mục 4).
     */
    public void updateRating(double ratingAvg, int ratingCount) {
        this.ratingAvg = ratingCount == 0 ? 0 : ratingAvg;
        this.ratingCount = ratingCount;
    }

    private void requireStatus(CompanyStatus expected, String message) {
        if (status != expected) {
            throw new ApiException(ErrorCode.INVALID_STATE_TRANSITION, message);
        }
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getLicenseNo() {
        return licenseNo;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    public double getServiceRadiusKm() {
        return serviceRadiusKm;
    }

    public CompanyStatus getStatus() {
        return status;
    }

    public String getStatusNote() {
        return statusNote;
    }

    public double getRatingAvg() {
        return ratingAvg;
    }

    public int getRatingCount() {
        return ratingCount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
