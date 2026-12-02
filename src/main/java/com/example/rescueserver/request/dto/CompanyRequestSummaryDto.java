package com.example.rescueserver.request.dto;

import java.time.Instant;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.request.RescueRequest;

/** Một dòng trong danh sách yêu cầu của công ty (UC-21) — không có thông tin liên hệ của người dùng. */
public record CompanyRequestSummaryDto(Long id, RequestStatus status, Instant createdAt, ServiceCode serviceCode,
                                       VehicleType vehicleType, IncidentCategory category, Urgency urgency,
                                       String addressText, double distanceKm, long estimatedPrice) {

    public static CompanyRequestSummaryDto from(RescueRequest r) {
        return new CompanyRequestSummaryDto(r.getId(), r.getStatus(), r.getCreatedAt(), r.getServiceCode(),
                r.getVehicleType(), r.getCategory(), r.getUrgency(), r.getAddressText(), r.getDistanceKm(),
                r.getEstimatedPrice());
    }
}
