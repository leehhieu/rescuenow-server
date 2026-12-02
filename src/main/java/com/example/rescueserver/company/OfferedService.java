package com.example.rescueserver.company;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Một dòng bảng giá của công ty: dịch vụ × loại xe (bảng {@code company_services}, UC-30). Giá dự kiến của yêu cầu
 * = {@code basePrice + pricePerKm × khoảng cách} (BR-11). Tắt ({@code active=false}) thì không tham gia ghép nối.
 */
@Entity
@Table(name = "company_services", uniqueConstraints = @UniqueConstraint(
        name = "uk_company_service_vehicle", columnNames = {"company_id", "service_code", "vehicle_type"}))
public class OfferedService {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "service_code", nullable = false, length = 20)
    private ServiceCode serviceCode;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vehicle_type", nullable = false, length = 10)
    private VehicleType vehicleType;

    @Column(name = "base_price", nullable = false)
    private long basePrice;

    @Column(name = "price_per_km", nullable = false)
    private long pricePerKm;

    @Column(nullable = false)
    private boolean active = true;

    protected OfferedService() {
        // cho JPA
    }

    public OfferedService(Company company, ServiceCode serviceCode, VehicleType vehicleType,
                          long basePrice, long pricePerKm, boolean active) {
        this.company = company;
        update(serviceCode, vehicleType, basePrice, pricePerKm, active);
    }

    public void update(ServiceCode serviceCode, VehicleType vehicleType, long basePrice, long pricePerKm,
                       boolean active) {
        this.serviceCode = serviceCode;
        this.vehicleType = vehicleType;
        this.basePrice = basePrice;
        this.pricePerKm = pricePerKm;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public ServiceCode getServiceCode() {
        return serviceCode;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public long getBasePrice() {
        return basePrice;
    }

    public long getPricePerKm() {
        return pricePerKm;
    }

    public boolean isActive() {
        return active;
    }
}
