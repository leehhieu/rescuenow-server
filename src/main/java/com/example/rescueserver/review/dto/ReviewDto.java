package com.example.rescueserver.review.dto;

import java.time.Instant;

import com.example.rescueserver.review.Review;

/** Đánh giá dịch vụ (UC-15) như người dùng / công ty thấy. */
public record ReviewDto(Long id, int rating, String comment, Instant createdAt) {

    public static ReviewDto from(Review review) {
        return new ReviewDto(review.getId(), review.getRating(), review.getComment(), review.getCreatedAt());
    }
}
