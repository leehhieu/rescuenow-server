package com.example.rescueserver.matching;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@code EtaStrategyTest} + {@code PriceCalculatorTest} của Plan/07 mục 6 (BR-11). */
class EtaAndPriceTest {

    private final EtaStrategy eta = new UrbanSpeedEtaStrategy(new EtaProperties(5, 25.0));
    private final PriceCalculator price = new PriceCalculator();

    @ParameterizedTest(name = "{0} km → {1} phút")
    @CsvSource({"0, 5", "3.7, 14", "10, 29", "0.1, 6", "25, 65"})
    void etaMinutes(double distanceKm, int expected) {
        assertThat(eta.etaMinutes(distanceKm)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0} + {1} × {2} km → {3} đ")
    @CsvSource({
            "45000, 5000, 3.7, 64000",   // 63 500 → làm tròn nửa lên
            "45000, 5000, 0,   45000",
            "50000, 5000, 0.1, 51000",   // 50 500 → 51 000
            "50000, 5000, 0.09, 50000",  // 50 450 → 50 000
            "150000, 10000, 12.3, 273000",
            "0, 0, 7.5, 0"})
    void estimate_roundsHalfUpToThousand(long base, long perKm, double km, long expected) {
        assertThat(price.estimate(base, perKm, km)).isEqualTo(expected);
    }
}
