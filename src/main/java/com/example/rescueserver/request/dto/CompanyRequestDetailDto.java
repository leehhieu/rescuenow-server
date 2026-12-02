package com.example.rescueserver.request.dto;

import java.time.Instant;
import java.util.List;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.review.dto.ReviewDto;

/**
 * Chi tiết yêu cầu cho công ty (UC-21…24) = {@link RequestDetailDto} bỏ {@code company}, thêm {@code customer}.
 * {@code customer} chỉ có sau khi công ty đã nhận (tối thiểu hoá dữ liệu cá nhân).
 */
public record CompanyRequestDetailDto(
        Long id, RequestStatus status, Instant createdAt, Instant updatedAt,
        VehicleType vehicleType, String description, String addressText, double lat, double lng,
        IncidentCategory category, Urgency urgency, ServiceCode serviceCode,
        RequestParts.Ai ai,
        RequestParts.Customer customer,
        RequestParts.Assignment assignment,
        double distanceKm, int etaMinutes, Instant expectedArrivalAt,
        long estimatedPrice, Long finalPrice,
        List<RequestParts.TimelineEntry> timeline,
        ReviewDto review, boolean canCancel, boolean canReview) {
}
