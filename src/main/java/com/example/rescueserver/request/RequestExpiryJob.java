package com.example.rescueserver.request;

import java.time.Clock;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Chạy {@link RequestExpiryService} định kỳ ({@code app.request.expiry-check-interval}, mặc định 30 giây — BR-06).
 * Tắt bằng {@code app.request.expiry-job-enabled=false} (profile test tắt để test tự gọi với đồng hồ cho trước).
 */
@Component
@ConditionalOnBooleanProperty(name = "app.request.expiry-job-enabled", matchIfMissing = true)
public class RequestExpiryJob {

    private final RequestExpiryService expiryService;
    private final Clock clock;

    public RequestExpiryJob(RequestExpiryService expiryService, Clock clock) {
        this.expiryService = expiryService;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.request.expiry-check-interval:30s}",
            initialDelayString = "${app.request.expiry-check-interval:30s}")
    public void run() {
        expiryService.expireOverdue(clock.instant());
    }
}
