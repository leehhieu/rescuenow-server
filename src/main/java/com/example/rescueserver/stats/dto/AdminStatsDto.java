package com.example.rescueserver.stats.dto;

import java.util.Map;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.user.Role;

/** Thống kê toàn hệ thống (UC-43, Plan/02-api.md mục 5.5). Tỉ lệ / trung bình là {@code null} khi chưa có dữ liệu. */
public record AdminStatsDto(
        Map<RequestStatus, Long> requestsByStatus,
        Map<ServiceCode, Long> requestsByService,
        Double acceptanceRate,
        Double expiredRate,
        Double avgResponseMinutes,
        Double avgRating,
        long reviewCount,
        Map<Role, Long> usersByRole,
        Map<CompanyStatus, Long> companiesByStatus) {
}
