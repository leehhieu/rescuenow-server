package com.example.rescueserver.common.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình JWT ({@code app.jwt.*}). Khởi động sẽ dừng ngay nếu thiếu secret hoặc secret quá ngắn,
 * vì HS256 cần khoá ≥ 256 bit.
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, Duration ttl) {

    public static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("Thiếu JWT_SECRET (≥ 32 ký tự) trong rescueserver/.env");
        }
        if (ttl == null) {
            ttl = Duration.ofHours(24);
        }
    }
}
