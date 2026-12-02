package com.example.rescueserver.matching;

import org.springframework.stereotype.Component;

/**
 * {@code ETA = ceil(chuẩn bị + khoảng cách / tốc độ × 60)} phút — mặc định 5 phút chuẩn bị, 25 km/h. Khoảng cách là
 * đường chim bay (Haversine) nên tốc độ đã được chọn thấp để bù đường vòng và tắc đường.
 */
@Component
public class UrbanSpeedEtaStrategy implements EtaStrategy {

    /** Bỏ sai số dấu phẩy động (vd 24.000000000000004) trước khi làm tròn lên. */
    private static final double EPSILON = 1e-9;

    private final int prepMinutes;
    private final double avgSpeedKmh;

    public UrbanSpeedEtaStrategy(EtaProperties properties) {
        this.prepMinutes = properties.prepMinutes();
        this.avgSpeedKmh = properties.avgSpeedKmh();
    }

    @Override
    public int etaMinutes(double distanceKm) {
        double minutes = prepMinutes + distanceKm * 60 / avgSpeedKmh;
        return (int) Math.ceil(minutes - EPSILON);
    }
}
