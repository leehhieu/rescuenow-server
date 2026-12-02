package com.example.rescueserver.matching;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

/** Điều kiện tìm đơn vị cứu hộ: dịch vụ cần, loại xe gặp sự cố, vị trí sự cố. */
public record MatchQuery(ServiceCode serviceCode, VehicleType vehicleType, double lat, double lng) {
}
