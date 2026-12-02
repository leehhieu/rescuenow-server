package com.example.rescueserver.request.dto;

import java.time.Instant;
import java.util.List;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.review.dto.ReviewDto;

/** Chi tiết yêu cầu cho người dùng (UC-13). {@code ai}, {@code assignment}, {@code expectedArrivalAt} có thể null. */
public record RequestDetailDto(
        Long id, RequestStatus status, Instant createdAt, Instant updatedAt,
        VehicleType vehicleType, String description, String addressText, double lat, double lng,
        IncidentCategory category, Urgency urgency, ServiceCode serviceCode,
        RequestParts.Ai ai,
        RequestParts.CompanyInfo company,
        RequestParts.Assignment assignment,
        double distanceKm, int etaMinutes, Instant expectedArrivalAt,
        long estimatedPrice, Long finalPrice,
        List<RequestParts.TimelineEntry> timeline,
        ReviewDto review, boolean canCancel, boolean canReview) {
}
