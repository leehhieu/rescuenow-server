package com.example.rescueserver.ai;

/** Dùng khi chưa cấu hình {@code AI_API_KEY}: báo {@code LLM_DISABLED} ngay, không chờ mạng. */
public class DisabledLlmClient implements LlmClient {

    @Override
    public String complete(LlmPrompt prompt) {
        throw new LlmUnavailableException(FallbackReason.LLM_DISABLED, "Chưa cấu hình AI_API_KEY");
    }
}
