package com.example.rescueserver.ai;

import java.util.List;

/** Dùng khi chưa cấu hình {@code AI_API_KEY}: báo {@code LLM_DISABLED} ngay → trợ lý truy xuất bằng từ khoá. */
public class DisabledEmbeddingClient implements EmbeddingClient {

    @Override
    public List<float[]> embed(List<String> texts) {
        throw new LlmUnavailableException(FallbackReason.LLM_DISABLED, "Chưa cấu hình AI_API_KEY");
    }
}
