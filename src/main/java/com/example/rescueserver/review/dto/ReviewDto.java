package com.example.rescueserver.review.dto;

import java.time.Instant;

/** Đánh giá dịch vụ (UC-15) như người dùng / công ty thấy. */
public record ReviewDto(Long id, int rating, String comment, Instant createdAt) {
}
