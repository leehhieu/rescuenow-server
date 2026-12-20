package com.example.rescueserver.integration;

import java.time.Instant;


import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Thay đồng hồ, LLM và embedding của ứng dụng bằng bản điều khiển được ({@code @Primary} thắng bean thật khi tiêm). */
@TestConfiguration
public class IntegrationTestConfig {

    @Bean
    @Primary
    public MutableClock mutableClock() {
        return new MutableClock(Instant.now());
    }

    @Bean
    @Primary
    public FakeLlmClient fakeLlmClient() {
        return new FakeLlmClient();
    }

    @Bean
    @Primary
    public FakeEmbeddingClient fakeEmbeddingClient() {
        return new FakeEmbeddingClient();
    }
}
