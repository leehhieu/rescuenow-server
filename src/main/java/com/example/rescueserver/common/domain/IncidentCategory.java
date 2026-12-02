package com.example.rescueserver.common.domain;

import java.util.List;

/**
 * Loại sự cố (Plan/01-du-lieu.md mục 2) kèm bảng mặc định "loại → dịch vụ đề xuất, mức khẩn cấp" — dùng chung cho
 * bộ phân loại theo luật và phần hậu xử lý kết quả LLM.
 */
public enum IncidentCategory {
    TIRE(Urgency.MEDIUM, ServiceCode.TIRE_REPAIR, ServiceCode.TIRE_REPLACE),
    BATTERY(Urgency.MEDIUM, ServiceCode.JUMP_START, ServiceCode.BATTERY_REPLACE),
    FUEL(Urgency.LOW, ServiceCode.FUEL_DELIVERY),
    ENGINE(Urgency.MEDIUM, ServiceCode.ONSITE_REPAIR, ServiceCode.TOWING),
    ACCIDENT(Urgency.HIGH, ServiceCode.TOWING, ServiceCode.ONSITE_REPAIR),
    LOCKOUT(Urgency.LOW, ServiceCode.LOCKOUT_SERVICE),
    OTHER(Urgency.MEDIUM, ServiceCode.ONSITE_REPAIR);

    private final Urgency defaultUrgency;
    private final List<ServiceCode> defaultServices;

    IncidentCategory(Urgency defaultUrgency, ServiceCode... defaultServices) {
        this.defaultUrgency = defaultUrgency;
        this.defaultServices = List.of(defaultServices);
    }

    public Urgency defaultUrgency() {
        return defaultUrgency;
    }

    /** Dịch vụ đề xuất theo thứ tự ưu tiên (danh sách bất biến). */
    public List<ServiceCode> defaultServices() {
        return defaultServices;
    }
}
