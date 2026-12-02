package com.example.rescueserver.matching;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Cấu hình ETA ({@code app.eta.*}): thời gian chuẩn bị và tốc độ trung bình trong nội thành. */
@ConfigurationProperties("app.eta")
public record EtaProperties(Integer prepMinutes, Double avgSpeedKmh) {

    public EtaProperties {
        prepMinutes = prepMinutes == null ? 5 : prepMinutes;
        avgSpeedKmh = avgSpeedKmh == null ? 25.0 : avgSpeedKmh;
        if (avgSpeedKmh <= 0) {
            throw new IllegalStateException("app.eta.avg-speed-kmh phải lớn hơn 0");
        }
    }
}
