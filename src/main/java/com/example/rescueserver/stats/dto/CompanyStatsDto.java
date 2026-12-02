package com.example.rescueserver.stats.dto;

import java.util.List;
import java.util.Map;

import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.review.dto.ReviewDto;

/**
 * Thống kê của một công ty (UC-33, Plan/02-api.md mục 5.4). Tỉ lệ / trung bình là {@code null} khi chưa có dữ liệu.
 * {@code ratingAvg}, {@code recentReviews} chỉ tính đánh giá không bị ẩn.
 */
public record CompanyStatsDto(
        long totalRequests,
        Map<RequestStatus, Long> byStatus,
        Double acceptanceRate,
        Double avgResponseMinutes,
        long revenue,
        Double ratingAvg,
        long ratingCount,
        List<ReviewDto> recentReviews) {
}
