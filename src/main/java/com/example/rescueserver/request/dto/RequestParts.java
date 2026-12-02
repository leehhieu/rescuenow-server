package com.example.rescueserver.request.dto;

import java.time.Instant;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.company.RescueVehicleKind;
import com.example.rescueserver.request.RequestStatus;

/** Các khối con của {@code RequestDetailDto} / {@code CompanyRequestDetailDto} (Plan/02-api.md mục 5.3–5.4). */
public final class RequestParts {

    private RequestParts() {
    }

    /** Gợi ý ban đầu của AI — để so với lựa chọn người dùng đã xác nhận. */
    public record Ai(IncidentCategory category, Urgency urgency, double confidence, AiSource source) {
    }

    public record CompanyInfo(Long id, String name, String phone, String address) {
    }

    public record Assignment(String vehiclePlate, RescueVehicleKind vehicleKind, String staffName,
                             Instant acceptedAt) {
    }

    /** {@code actorRole} = {@code USER} / {@code COMPANY} / {@code ADMIN} / {@code SYSTEM} (job hết hạn). */
    public record TimelineEntry(RequestStatus fromStatus, RequestStatus toStatus, Instant at, String actorRole,
                                String note) {
    }

    public record Customer(String fullName, String phone) {
    }
}
