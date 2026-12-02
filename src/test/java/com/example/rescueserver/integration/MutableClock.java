package com.example.rescueserver.integration;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Đồng hồ tua được cho test tích hợp: thay bean {@link Clock} của ứng dụng (đánh dấu {@code @Primary}) nên mọi chỗ lấy
 * giờ — tạo yêu cầu, phát / kiểm hạn JWT, job hết hạn — cùng nhìn thấy thời gian đã tua.
 */
public class MutableClock extends Clock {

    private volatile Instant now;

    public MutableClock(Instant start) {
        this.now = start;
    }

    public void set(Instant instant) {
        this.now = instant;
    }

    public void advance(Duration duration) {
        this.now = now.plus(duration);
    }

    @Override
    public Instant instant() {
        return now;
    }

    @Override
    public ZoneId getZone() {
        return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return this;
    }
}
