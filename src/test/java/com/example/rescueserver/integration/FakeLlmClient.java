package com.example.rescueserver.integration;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;

import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmClient;
import com.example.rescueserver.ai.LlmPrompt;
import com.example.rescueserver.ai.LlmUnavailableException;

/**
 * LLM giả cho test tích hợp — thay {@link LlmClient} thật, không gọi mạng. Ba chế độ:
 * {@code OK} trả đúng chuỗi JSON cho trước; {@code TIMEOUT} ném lỗi hết giờ như {@code GeminiLlmClient};
 * {@code INVALID_JSON} trả chuỗi không phải JSON (bộ hậu xử lý sẽ từ chối). Đếm số lần được gọi.
 */
public class FakeLlmClient implements LlmClient {

    public enum Mode { OK, TIMEOUT, INVALID_JSON }

    private volatile Mode mode = Mode.OK;
    private volatile String okResponse;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile LlmPrompt lastPrompt;

    public void respondWith(String json) {
        this.mode = Mode.OK;
        this.okResponse = json;
    }

    public void timeout() {
        this.mode = Mode.TIMEOUT;
    }

    public void invalidJson() {
        this.mode = Mode.INVALID_JSON;
    }

    public int calls() {
        return calls.get();
    }

    /** Prompt của lần gọi gần nhất (kiểm dữ liệu gửi cho LLM, vd đã che SĐT). */
    public LlmPrompt lastPrompt() {
        return lastPrompt;
    }

    public void reset() {
        mode = Mode.OK;
        okResponse = null;
        calls.set(0);
        lastPrompt = null;
    }

    @Override
    public String complete(LlmPrompt prompt) {
        calls.incrementAndGet();
        lastPrompt = prompt;
        return switch (mode) {
            case OK -> {
                if (okResponse == null) {
                    throw new IllegalStateException("Test chưa đặt kết quả cho FakeLlmClient");
                }
                yield okResponse;
            }
            case TIMEOUT -> throw new LlmUnavailableException(FallbackReason.TIMEOUT, "LLM giả: hết thời gian chờ");
            case INVALID_JSON -> "Xin lỗi, tôi không chắc đây là sự cố gì.";
        };
    }

    /** JSON đúng schema mà {@code LlmResultPostProcessor} chấp nhận. */
    public static String result(String category, String urgency, double confidence, String... services) {
        return """
                {"category": "%s", "urgency": "%s", "suggestedServices": [%s], "confidence": %s,
                 "explanation": "Kết quả giả cho test tích hợp"}
                """.formatted(category, urgency,
                String.join(", ", Arrays.stream(services).map(s -> "\"" + s + "\"").toList()), confidence);
    }

    /** JSON đúng schema mà {@code AssistantPostProcessor} chấp nhận (một lượt chat). */
    public static String chat(String reply, boolean relevant, String category, String urgency, String serviceCode,
                              double confidence, boolean needsRescue, String... sources) {
        return """
                {"reply": "%s", "relevant": %s, "category": "%s", "urgency": "%s", "serviceCode": "%s",
                 "confidence": %s, "needsRescue": %s, "sources": [%s]}
                """.formatted(reply, relevant, category, urgency, serviceCode, confidence, needsRescue,
                String.join(", ", Arrays.stream(sources).map(s -> "\"" + s + "\"").toList()));
    }
}
