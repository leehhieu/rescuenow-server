package com.example.rescueserver.stats;

import java.time.Duration;
import java.util.Collection;
import java.util.List;

/**
 * Phép tính dùng chung cho thống kê, viết bằng Java (không dùng hàm thời gian / phân vị riêng của từng CSDL) để chạy
 * giống nhau trên MySQL và H2. Chỉ số không có dữ liệu (mẫu số = 0) trả {@code null} — app hiện "—" thay vì 0 gây hiểu
 * nhầm.
 */
final class StatsMath {

    private StatsMath() {
    }

    /** {@code numerator / denominator}, làm tròn 3 chữ số; {@code null} khi mẫu số = 0. */
    static Double ratio(long numerator, long denominator) {
        return denominator == 0 ? null : round((double) numerator / denominator, 3);
    }

    /** Trung bình số phút, làm tròn 1 chữ số; {@code null} khi danh sách rỗng. */
    static Double averageMinutes(Collection<Duration> durations) {
        if (durations.isEmpty()) {
            return null;
        }
        double totalSeconds = durations.stream().mapToDouble(d -> d.toMillis() / 1000.0).sum();
        return round(totalSeconds / durations.size() / 60, 1);
    }

    /** Trung bình làm tròn {@code digits} chữ số; {@code null} khi không có giá trị. */
    static Double average(Double value, int digits) {
        return value == null ? null : round(value, digits);
    }

    /** Trung bình số nguyên, làm tròn tới đơn vị; {@code null} khi rỗng. */
    static Long averageLong(List<Integer> values) {
        return values.isEmpty() ? null
                : Math.round(values.stream().mapToLong(Integer::longValue).average().orElse(0));
    }

    /**
     * Phân vị 95 theo phương pháp "nearest-rank": sắp xếp tăng dần, lấy phần tử thứ {@code ceil(0.95 × n)} (đếm từ 1)
     * — luôn là một giá trị đã quan sát được, dễ giải thích trong báo cáo. {@code null} khi rỗng.
     */
    static Long p95(List<Integer> values) {
        if (values.isEmpty()) {
            return null;
        }
        List<Integer> sorted = values.stream().sorted().toList();
        int rank = (int) Math.ceil(0.95 * sorted.size());
        return sorted.get(rank - 1).longValue();
    }

    static double round(double value, int digits) {
        double factor = Math.pow(10, digits);
        return Math.round(value * factor) / factor;
    }
}
