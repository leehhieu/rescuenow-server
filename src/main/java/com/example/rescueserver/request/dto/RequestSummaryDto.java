package com.example.rescueserver.request.dto;

import java.time.Instant;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.request.RescueRequest;

/** Một dòng lịch sử yêu cầu của người dùng (UC-16). {@code price} = giá cuối nếu có, không thì giá dự kiến. */
public record RequestSummaryDto(Long id, RequestStatus status, Instant createdAt, ServiceCode serviceCode,
                                IncidentCategory category, String companyName, String addressText, long price) {

    public static RequestSummaryDto from(RescueRequest r) {
        return new RequestSummaryDto(r.getId(), r.getStatus(), r.getCreatedAt(), r.getServiceCode(), r.getCategory(),
                r.getCompany().getName(), r.getAddressText(),
                r.getFinalPrice() != null ? r.getFinalPrice() : r.getEstimatedPrice());
    }
}
