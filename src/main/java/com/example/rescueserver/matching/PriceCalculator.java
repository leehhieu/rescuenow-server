package com.example.rescueserver.matching;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Component;

/**
 * BR-11: giá dự kiến = giá cơ bản + giá/km × khoảng cách, làm tròn nửa lên (HALF_UP) tới 1 000 đ. Tính bằng
 * {@link BigDecimal} để không lệch vì số thực (45 000 + 5 000 × 3,7 = 63 500 → 64 000).
 */
@Component
public class PriceCalculator {

    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    public long estimate(long basePrice, long pricePerKm, double distanceKm) {
        BigDecimal raw = BigDecimal.valueOf(basePrice)
                .add(BigDecimal.valueOf(pricePerKm).multiply(BigDecimal.valueOf(distanceKm)));
        return raw.divide(THOUSAND, 0, RoundingMode.HALF_UP).multiply(THOUSAND).longValueExact();
    }
}
