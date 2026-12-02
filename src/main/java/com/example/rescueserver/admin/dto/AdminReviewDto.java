package com.example.rescueserver.admin.dto;

import java.time.Instant;

import com.example.rescueserver.review.Review;

/** Đánh giá trong màn kiểm duyệt của admin (UC-42, Plan/02-api.md mục 5.5). */
public record AdminReviewDto(Long id, Long requestId, String companyName, String userName, int rating,
                             String comment, boolean hidden, Instant createdAt) {

    public static AdminReviewDto from(Review r) {
        return new AdminReviewDto(r.getId(), r.getRequest().getId(), r.getRequest().getCompany().getName(),
                r.getRequest().getUser().getFullName(), r.getRating(), r.getComment(), r.isHidden(),
                r.getCreatedAt());
    }
}
