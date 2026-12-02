package com.example.rescueserver.review;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import com.example.rescueserver.request.RescueRequest;

/**
 * Đánh giá sau dịch vụ (bảng {@code reviews}, Plan/01-du-lieu.md mục 3.8). Mỗi yêu cầu tối đa một đánh giá (BR-08,
 * ràng buộc UNIQUE trên {@code request_id}). Không lưu {@code user_id}, {@code company_id} — suy ra qua yêu cầu (3NF).
 * Admin ẩn (UC-42) thì không tính vào điểm trung bình của công ty.
 */
@Entity
@Table(name = "reviews")
public class Review {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "request_id", nullable = false, unique = true)
    private RescueRequest request;

    @Column(nullable = false, columnDefinition = "TINYINT")
    private int rating;

    @Column(length = 500)
    private String comment;

    @Column(nullable = false)
    private boolean hidden;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected Review() {
        // cho JPA
    }

    public Review(RescueRequest request, int rating, String comment, Instant createdAt) {
        this.request = request;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
    }

    public void hide() {
        this.hidden = true;
    }

    public void unhide() {
        this.hidden = false;
    }

    public Long getId() {
        return id;
    }

    public RescueRequest getRequest() {
        return request;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public boolean isHidden() {
        return hidden;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
