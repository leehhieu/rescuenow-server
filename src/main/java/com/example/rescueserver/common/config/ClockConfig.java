package com.example.rescueserver.common.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Mọi chỗ lấy thời gian hiện tại đều qua bean {@link Clock} này để test điều khiển được thời gian
 * (token hết hạn, job chuyển yêu cầu sang EXPIRED…).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
