package com.example.rescueserver.ai;

/** Lý do chuyển sang bộ luật (ghi vào log để đo tỉ lệ fallback). */
public enum FallbackReason {
    /** Chưa cấu hình AI_API_KEY. */
    LLM_DISABLED,
    /** LLM không trả lời trong {@code app.ai.timeout}. */
    TIMEOUT,
    /** LLM trả HTTP 4xx/5xx (kể cả 429 hết hạn mức) hoặc lỗi kết nối. */
    HTTP_ERROR,
    /** LLM trả nội dung không đọc được / sai schema. */
    INVALID_RESPONSE,
    /** Lỗi khác không lường trước. */
    UNEXPECTED_ERROR
}
