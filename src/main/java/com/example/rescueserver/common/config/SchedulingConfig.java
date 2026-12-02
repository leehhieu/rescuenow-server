package com.example.rescueserver.common.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật {@code @Scheduled} cho các job định kỳ (job hết hạn yêu cầu — BR-06). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
