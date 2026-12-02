package com.example.rescueserver.ai;

import com.example.rescueserver.common.domain.VehicleType;

/**
 * Đầu vào của bộ phân loại: <b>chỉ</b> mô tả và loại xe — không họ tên, SĐT, vị trí (NFR-08, tối thiểu dữ liệu gửi
 * cho LLM).
 */
public record ClassificationInput(String description, VehicleType vehicleType) {
}
