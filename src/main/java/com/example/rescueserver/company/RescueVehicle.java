package com.example.rescueserver.company;

import java.util.Map;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.common.validation.ValidationMessages;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Xe cứu hộ của công ty (bảng {@code rescue_vehicles}, UC-31). Người dùng chỉ đặt được {@code AVAILABLE} /
 * {@code MAINTENANCE}; {@code BUSY} chỉ qua {@link #markBusy()} / {@link #markAvailable()} khi nhận / hoàn tất yêu
 * cầu (P5). Có {@code @Version} để hai yêu cầu không cùng lấy một xe.
 */
@Entity
@Table(name = "rescue_vehicles",
        indexes = @Index(name = "idx_rescue_vehicles_company_status", columnList = "company_id, status"))
public class RescueVehicle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    @Column(name = "plate_no", nullable = false, unique = true, length = 15)
    private String plateNo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vehicle_kind", nullable = false, length = 15)
    private RescueVehicleKind vehicleKind;

    @Column(length = 255)
    private String equipment;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 12)
    private RescueVehicleStatus status;

    @Version
    @Column(nullable = false)
    private long version;

    protected RescueVehicle() {
        // cho JPA
    }

    public RescueVehicle(Company company, String plateNo, RescueVehicleKind vehicleKind, String equipment,
                         RescueVehicleStatus status) {
        this.company = company;
        this.plateNo = plateNo;
        this.vehicleKind = vehicleKind;
        this.equipment = equipment;
        this.status = requireUserSettable(status);
    }

    /** Sửa thông tin xe từ màn hình quản lý đội xe. Xe đang làm nhiệm vụ thì không sửa được. */
    public void updateDetails(String plateNo, RescueVehicleKind vehicleKind, String equipment,
                              RescueVehicleStatus status) {
        requireNotBusy();
        RescueVehicleStatus newStatus = requireUserSettable(status);
        this.plateNo = plateNo;
        this.vehicleKind = vehicleKind;
        this.equipment = equipment;
        this.status = newStatus;
    }

    public void requireNotBusy() {
        if (status == RescueVehicleStatus.BUSY) {
            throw new ApiException(ErrorCode.RESOURCE_IN_USE, "Xe đang làm nhiệm vụ, không thể thay đổi");
        }
    }

    /** Hệ thống đặt khi công ty nhận yêu cầu với xe này (BR-07). */
    public void markBusy() {
        if (status != RescueVehicleStatus.AVAILABLE) {
            throw new ApiException(ErrorCode.VEHICLE_NOT_AVAILABLE);
        }
        this.status = RescueVehicleStatus.BUSY;
    }

    /** Hệ thống đặt khi yêu cầu hoàn tất. */
    public void markAvailable() {
        this.status = RescueVehicleStatus.AVAILABLE;
    }

    private static RescueVehicleStatus requireUserSettable(RescueVehicleStatus status) {
        if (status == null) {
            return RescueVehicleStatus.AVAILABLE;
        }
        if (status == RescueVehicleStatus.BUSY) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, ErrorCode.VALIDATION_ERROR.defaultMessage(),
                    Map.of("status", ValidationMessages.VEHICLE_STATUS));
        }
        return status;
    }

    public Long getId() {
        return id;
    }

    public Company getCompany() {
        return company;
    }

    public String getPlateNo() {
        return plateNo;
    }

    public RescueVehicleKind getVehicleKind() {
        return vehicleKind;
    }

    public String getEquipment() {
        return equipment;
    }

    public RescueVehicleStatus getStatus() {
        return status;
    }

    public long getVersion() {
        return version;
    }
}
