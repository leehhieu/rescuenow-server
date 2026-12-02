package com.example.rescueserver.ai;

import java.util.Map;

/**
 * Lời gọi LLM ở dạng trung lập với nhà cung cấp: chỉ dẫn hệ thống, nội dung người dùng và JSON Schema của đầu ra.
 * Mỗi {@link LlmClient} tự chuyển sang định dạng của API mình.
 */
public record LlmPrompt(String systemInstruction, String userText, Map<String, Object> responseSchema) {
}
