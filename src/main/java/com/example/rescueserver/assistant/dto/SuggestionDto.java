package com.example.rescueserver.assistant.dto;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

/**
 * Kết quả phân loại sự cố của lượt chat — chỉ là gợi ý để điền sẵn form tạo yêu cầu (human-in-the-loop).
 * {@code lowConfidence = true} → app không chọn sẵn loại sự cố / dịch vụ (BR-10).
 */
public record SuggestionDto(
        IncidentCategory category,
        Urgency urgency,
        ServiceCode serviceCode,
        VehicleType vehicleType,
        double confidence,
        boolean lowConfidence) {
}
