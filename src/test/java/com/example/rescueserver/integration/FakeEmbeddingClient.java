package com.example.rescueserver.integration;

import com.example.rescueserver.ai.EmbeddingClient;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmUnavailableException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Embedding giả cho test, không gọi mạng. Mặc định <b>tắt</b> (ném {@code LLM_DISABLED} như khi chưa có key → truy
 * xuất bằng từ khoá). {@link #enable(String...)} bật chế độ "túi từ": mỗi chiều là một từ cho trước, vector = có/không
 * chứa từ đó (đã chuẩn hoá) — đủ để kiểm cosine chọn đúng đoạn mà không cần model thật.
 */
public class FakeEmbeddingClient implements EmbeddingClient {

    private volatile List<String> vocabulary;
    private final AtomicInteger calls = new AtomicInteger();

    public void enable(String... words) {
        vocabulary = List.of(words);
    }

    public void disable() {
        vocabulary = null;
    }

    public int calls() {
        return calls.get();
    }

    public void reset() {
        vocabulary = null;
        calls.set(0);
    }

    @Override
    public List<float[]> embed(List<String> texts) {
        calls.incrementAndGet();
        List<String> words = vocabulary;
        if (words == null) {
            throw new LlmUnavailableException(FallbackReason.LLM_DISABLED, "Embedding giả đang tắt");
        }
        List<float[]> out = new ArrayList<>();
        for (String text : texts) {
            String lower = text.toLowerCase(Locale.ROOT);
            float[] v = new float[words.size()];
            for (int i = 0; i < words.size(); i++) {
                v[i] = lower.contains(words.get(i)) ? 1f : 0f;
            }
            out.add(EmbeddingClient.normalize(v));
        }
        return out;
    }
}
