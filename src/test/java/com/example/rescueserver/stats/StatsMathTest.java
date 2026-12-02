package com.example.rescueserver.stats;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

/** Phép tính thống kê thuần (không cần Spring): tỉ lệ, trung bình phút, phân vị 95 nearest-rank. */
class StatsMathTest {

    @Test
    void ratio_roundsToThreeDigits_andIsNullWhenNoDenominator() {
        assertThat(StatsMath.ratio(2, 3)).isEqualTo(0.667);
        assertThat(StatsMath.ratio(0, 5)).isEqualTo(0.0);
        assertThat(StatsMath.ratio(0, 0)).isNull();
    }

    @Test
    void averageMinutes_usesSeconds_andRoundsToOneDigit() {
        assertThat(StatsMath.averageMinutes(List.of(Duration.ofSeconds(90), Duration.ofMinutes(2)))).isEqualTo(1.8);
        assertThat(StatsMath.averageMinutes(List.of())).isNull();
    }

    @Test
    void p95_nearestRank() {
        assertThat(StatsMath.p95(List.of(7))).isEqualTo(7);
        assertThat(StatsMath.p95(List.of(30, 10, 20))).isEqualTo(30);                 // hạng ceil(2,85) = 3
        List<Integer> oneToHundred = IntStream.rangeClosed(1, 100).boxed().toList();
        assertThat(StatsMath.p95(oneToHundred)).isEqualTo(95);                        // hạng 95
        assertThat(StatsMath.p95(IntStream.rangeClosed(1, 20).boxed().toList())).isEqualTo(19);  // hạng 19
        assertThat(StatsMath.p95(List.of())).isNull();
    }

    @Test
    void averageLong_roundsHalfUp() {
        assertThat(StatsMath.averageLong(List.of(1, 2))).isEqualTo(2);
        assertThat(StatsMath.averageLong(List.of())).isNull();
    }
}
