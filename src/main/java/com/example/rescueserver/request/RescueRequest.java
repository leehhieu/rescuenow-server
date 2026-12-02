package com.example.rescueserver.request;

import java.time.Instant;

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

import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.user.User;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Yêu cầu cứu hộ (bảng {@code rescue_requests}, Plan/01-du-lieu.md mục 3.6).
 *
 * <p>{@code status} <b>không có setter</b>: chỉ đổi qua {@link #accept}, {@link #start}, {@link #complete},
 * {@link #cancel}, {@link #expire} — mỗi hàm lấy đối tượng {@link RequestState} của trạng thái hiện tại rồi uỷ quyền
 * (State pattern). {@code @Version} chặn hai bên cùng sửa một phiên bản (BR-07): bên đến sau nhận 409
 * {@code CONCURRENT_UPDATE}. Khoảng cách, giá dự kiến, ETA là giá trị <b>chụp lúc tạo</b> do server tự tính.
 */
@Entity
@Table(name = "rescue_requests", indexes = {
        @Index(name = "idx_rescue_requests_user_status", columnList = "user_id, status"),
        @Index(name = "idx_rescue_requests_company_status", columnList = "company_id, status"),
        @Index(name = "idx_rescue_requests_status_created", columnList = "status, created_at")})
public class RescueRequest {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "company_id", nullable = false)
    private Company company;

    /** {@code NULL} chỉ ở dữ liệu seed lịch sử ("nhập trước khi có AI"). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "classification_id")
    private AiClassificationLog classification;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vehicle_type", nullable = false, length = 10)
    private VehicleType vehicleType;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false)
    private double lat;

    @Column(nullable = false)
    private double lng;

    @Column(name = "address_text", nullable = false, length = 255)
    private String addressText;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private IncidentCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Urgency urgency;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "service_code", nullable = false, length = 20)
    private ServiceCode serviceCode;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 12)
    private RequestStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "vehicle_id")
    private RescueVehicle vehicle;

    @Column(name = "staff_name", length = 100)
    private String staffName;

    @Column(name = "distance_km", nullable = false)
    private double distanceKm;

    @Column(name = "estimated_price", nullable = false)
    private long estimatedPrice;

    @Column(name = "eta_minutes", nullable = false)
    private int etaMinutes;

    @Column(name = "final_price")
    private Long finalPrice;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** Khử chuẩn hoá có chủ đích: suy ra được từ lịch sử, giữ lại để thống kê thời gian phản hồi đơn giản. */
    @Column(name = "accepted_at")
    private Instant acceptedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected RescueRequest() {
        // cho JPA
    }

    /** Yêu cầu mới luôn ở {@code PENDING}. */
    public RescueRequest(User user, Company company, AiClassificationLog classification, Incident incident,
                         Quote quote, Instant createdAt) {
        this.user = user;
        this.company = company;
        this.classification = classification;
        this.vehicleType = incident.vehicleType();
        this.description = incident.description();
        this.lat = incident.lat();
        this.lng = incident.lng();
        this.addressText = incident.addressText();
        this.category = incident.category();
        this.urgency = incident.urgency();
        this.serviceCode = incident.serviceCode();
        this.distanceKm = quote.distanceKm();
        this.estimatedPrice = quote.estimatedPrice();
        this.etaMinutes = quote.etaMinutes();
        this.status = RequestStatus.PENDING;
        this.createdAt = createdAt;
        this.updatedAt = createdAt;
    }

    /** Thông tin sự cố người dùng xác nhận (có thể khác gợi ý của AI — human-in-the-loop). */
    public record Incident(VehicleType vehicleType, String description, double lat, double lng, String addressText,
                           IncidentCategory category, Urgency urgency, ServiceCode serviceCode) {
    }

    /** Giá trị server tự tính lúc tạo (BR-11), không nhận từ client. */
    public record Quote(double distanceKm, long estimatedPrice, int etaMinutes) {
    }

    // ---- Hành động nghiệp vụ: uỷ quyền cho đối tượng trạng thái ----

    /** UC-22, BR-07: công ty nhận, điều xe (chuyển {@code BUSY}) và nhân viên, phản hồi ETA. */
    public void accept(RescueVehicle vehicle, String staffName, int etaMinutes, Instant now) {
        state().accept(this, vehicle, staffName, etaMinutes, now);
    }

    /** UC-23: công ty đến hiện trường. */
    public void start(Instant now) {
        state().start(this, now);
    }

    /** UC-24: hoàn tất, ghi giá cuối (tiền mặt), trả xe về {@code AVAILABLE}. */
    public void complete(long finalPrice, Instant now) {
        state().complete(this, finalPrice, now);
    }

    /** UC-14, BR-05: người dùng huỷ khi còn chờ. */
    public void cancel(Instant now) {
        state().cancel(this, now);
    }

    /** BR-06: job hết hạn. */
    public void expire(Instant now) {
        state().expire(this, now);
    }

    private RequestState state() {
        return RequestState.of(status);
    }

    // ---- Chỉ các lớp trạng thái (cùng package) gọi ----

    void moveTo(RequestStatus next, Instant now) {
        this.status = next;
        this.updatedAt = now;
    }

    void assign(RescueVehicle assignedVehicle, String assignedStaff, int confirmedEta, Instant now) {
        this.vehicle = assignedVehicle;
        this.staffName = assignedStaff;
        this.etaMinutes = confirmedEta;
        this.acceptedAt = now;
    }

    void recordCompletion(long price, Instant now) {
        this.finalPrice = price;
        this.completedAt = now;
    }

    public boolean isOpen() {
        return RequestStatus.OPEN.contains(status);
    }

    /** Thời điểm dự kiến công ty tới = lúc nhận + ETA; {@code null} khi chưa được nhận. */
    public Instant getExpectedArrivalAt() {
        return acceptedAt == null ? null : acceptedAt.plusSeconds(60L * etaMinutes);
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public Company getCompany() {
        return company;
    }

    public AiClassificationLog getClassification() {
        return classification;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public String getDescription() {
        return description;
    }

    public double getLat() {
        return lat;
    }

    public double getLng() {
        return lng;
    }

    public String getAddressText() {
        return addressText;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public Urgency getUrgency() {
        return urgency;
    }

    public ServiceCode getServiceCode() {
        return serviceCode;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public RescueVehicle getVehicle() {
        return vehicle;
    }

    public String getStaffName() {
        return staffName;
    }

    public double getDistanceKm() {
        return distanceKm;
    }

    public long getEstimatedPrice() {
        return estimatedPrice;
    }

    public int getEtaMinutes() {
        return etaMinutes;
    }

    public Long getFinalPrice() {
        return finalPrice;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getAcceptedAt() {
        return acceptedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public long getVersion() {
        return version;
    }
}
