package com.example.rescueserver.matching;

/** Strategy: ước lượng thời gian công ty tới hiện trường (phút) từ khoảng cách. Công ty sửa được khi nhận (ADR-011). */
public interface EtaStrategy {

    int etaMinutes(double distanceKm);
}
