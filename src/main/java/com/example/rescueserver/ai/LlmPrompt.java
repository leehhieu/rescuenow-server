package com.example.rescueserver.ai;

import java.util.List;
import java.util.Map;

/**
 * Lời gọi LLM ở dạng trung lập với nhà cung cấp: chỉ dẫn hệ thống, các lượt hội thoại (lượt cuối là của người dùng)
 * và JSON Schema của đầu ra. Mỗi {@link LlmClient} tự chuyển sang định dạng của API mình.
 */
public record LlmPrompt(String systemInstruction, List<Turn> turns, Map<String, Object> responseSchema) {

    /** Vai trò của một lượt: người dùng hay mô hình (lời đáp trước đó của trợ lý). */
    public enum Role { USER, MODEL }

    /** Một lượt hội thoại. */
    public record Turn(Role role, String text) {
    }

    public LlmPrompt {
        if (turns == null || turns.isEmpty() || turns.getLast().role() != Role.USER) {
            throw new IllegalArgumentException("Lượt cuối của prompt phải là của người dùng");
        }
        turns = List.copyOf(turns);
    }

    /** Prompt một lượt (bộ phân loại sự cố). */
    public LlmPrompt(String systemInstruction, String userText, Map<String, Object> responseSchema) {
        this(systemInstruction, List.of(new Turn(Role.USER, userText)), responseSchema);
    }

    /** Nội dung lượt cuối của người dùng. */
    public String userText() {
        return turns.getLast().text();
    }
}
