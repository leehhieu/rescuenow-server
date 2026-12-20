package com.example.rescueserver.integration;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.example.rescueserver.IntegrationTestBase;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/**
 * Cơ sở cho luồng tích hợp đầu–cuối: toàn bộ ứng dụng trên H2 (profile {@code test}: seed tắt, job hết hạn tắt), đồng
 * hồ tua được và LLM giả. Đồng hồ bắt đầu từ giờ thật (làm tròn giây) mỗi test để JWT phát ra luôn còn hạn.
 */
@Import(IntegrationTestConfig.class)
abstract class IntegrationFlowBase extends IntegrationTestBase {

    /** Mật khẩu cho tài khoản đăng ký qua API trong luồng (admin tạo bằng repository dùng {@code PASSWORD}). */
    protected static final String FLOW_PASSWORD = "Matkhau@123";

    @Autowired
    protected MutableClock mutableClock;
    @Autowired
    protected FakeLlmClient fakeLlm;
    @Autowired
    protected FakeEmbeddingClient fakeEmbedding;

    protected ApiTestClient api;

    @BeforeEach
    void setUpFlow() {
        mutableClock.set(Instant.now().truncatedTo(ChronoUnit.SECONDS));
        fakeLlm.reset();
        fakeEmbedding.reset();
        api = new ApiTestClient(mvc);
    }
}
