package com.example.rescueserver.request;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Cấu hình vòng đời yêu cầu ({@code app.request.*}). {@code pendingTimeout} đọc từ
 * {@code APP_REQUEST_PENDING_TIMEOUT} (mặc định 5 phút, demo có thể đặt 1m) — BR-06.
 */
@ConfigurationProperties("app.request")
public record RequestProperties(Duration pendingTimeout, Duration expiryCheckInterval, Boolean expiryJobEnabled) {

    public RequestProperties {
        pendingTimeout = pendingTimeout == null ? Duration.ofMinutes(5) : pendingTimeout;
        expiryCheckInterval = expiryCheckInterval == null ? Duration.ofSeconds(30) : expiryCheckInterval;
        expiryJobEnabled = expiryJobEnabled == null || expiryJobEnabled;
    }
}
