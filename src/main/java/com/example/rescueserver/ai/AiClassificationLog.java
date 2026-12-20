package com.example.rescueserver.ai;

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

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.user.User;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Nhật ký mỗi lần phân loại (bảng {@code ai_classification_logs}, Plan/01-du-lieu.md mục 3.5). {@code id} chính là
 * {@code classificationId} trả cho app; yêu cầu cứu hộ (P5) tham chiếu tới đây. <b>Không lưu nguyên văn mô tả</b> —
 * chỉ {@code inputHash} (tối thiểu dữ liệu cá nhân).
 */
@Entity
@Table(name = "ai_classification_logs", indexes = @Index(name = "idx_ai_log_created_at", columnList = "created_at"))
public class AiClassificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "input_hash", nullable = false, length = 64, columnDefinition = "CHAR(64)")
    private String inputHash;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vehicle_type", nullable = false, length = 10)
    private VehicleType vehicleType;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private AiSource source;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private IncidentCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Urgency urgency;

    @Column(nullable = false)
    private double confidence;

    @Column(name = "result_json", nullable = false, columnDefinition = "TEXT")
    private String resultJson;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "fallback_reason", length = 30)
    private FallbackReason fallbackReason;

    @Column(name = "latency_ms", nullable = false)
    private int latencyMs;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** {@code null} ở bản ghi trước P14 (coi như {@code FORM}). */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 10)
    private AiChannel channel;

    /** Chỉ có ở lượt chat. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "retrieval_source", length = 10)
    private RetrievalSource retrievalSource;

    protected AiClassificationLog() {
        // cho JPA
    }

    public AiClassificationLog(User user, String inputHash, VehicleType vehicleType, ClassificationResult result,
                               String resultJson, int latencyMs, Instant createdAt) {
        this.user = user;
        this.inputHash = inputHash;
        this.vehicleType = vehicleType;
        this.source = result.source();
        this.category = result.category();
        this.urgency = result.urgency();
        this.confidence = result.confidence();
        this.resultJson = resultJson;
        this.fallbackReason = result.fallbackReason();
        this.latencyMs = latencyMs;
        this.createdAt = createdAt;
        this.channel = AiChannel.FORM;
    }

    /** Log một lượt chat với trợ lý AI (UC-17). */
    public static AiClassificationLog chat(User user, String inputHash, VehicleType vehicleType,
                                           ClassificationResult result, String resultJson, int latencyMs,
                                           RetrievalSource retrievalSource, Instant createdAt) {
        AiClassificationLog log = new AiClassificationLog(user, inputHash, vehicleType, result, resultJson, latencyMs,
                createdAt);
        log.channel = AiChannel.CHAT;
        log.retrievalSource = retrievalSource;
        return log;
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public String getInputHash() {
        return inputHash;
    }

    public VehicleType getVehicleType() {
        return vehicleType;
    }

    public AiSource getSource() {
        return source;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public Urgency getUrgency() {
        return urgency;
    }

    public double getConfidence() {
        return confidence;
    }

    public String getResultJson() {
        return resultJson;
    }

    public FallbackReason getFallbackReason() {
        return fallbackReason;
    }

    public int getLatencyMs() {
        return latencyMs;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public AiChannel getChannel() {
        return channel;
    }

    public RetrievalSource getRetrievalSource() {
        return retrievalSource;
    }
}
