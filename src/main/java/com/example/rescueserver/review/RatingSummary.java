package com.example.rescueserver.review;

/** Kết quả gộp điểm đánh giá; {@code average} là {@code null} khi chưa có đánh giá nào. */
public record RatingSummary(Double average, Long count) {

    public double averageOrZero() {
        return average == null ? 0 : average;
    }

    public int countAsInt() {
        return count == null ? 0 : count.intValue();
    }
}
