package com.example.rescueserver.matching.dto;

import java.time.Instant;
import java.util.List;

import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;

/**
 * Hồ sơ công khai của một công ty đã duyệt (UC-18). Không có mã số doanh nghiệp, ghi chú trạng thái của admin, cũng
 * không có tên người viết đánh giá.
 */
public record CompanyPublicDto(
        Long companyId,
        String companyName,
        String companyPhone,
        String address,
        double serviceRadiusKm,
        double distanceKm,
        int etaMinutes,
        double ratingAvg,
        int ratingCount,
        boolean inRange,
        boolean hasAvailableVehicle,
        List<PriceDto> prices,
        List<ReviewDto> reviews) {

    /** Một dòng bảng giá đang bật; {@code estimatedPrice} theo BR-11 với khoảng cách tới vị trí đã chọn. */
    public record PriceDto(ServiceCode serviceCode, VehicleType vehicleType, long basePrice, long pricePerKm,
                           long estimatedPrice) {
    }

    public record ReviewDto(int rating, String comment, Instant createdAt) {
    }
}
