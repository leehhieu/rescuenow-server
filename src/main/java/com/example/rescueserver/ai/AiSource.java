package com.example.rescueserver.ai;

/** Nguồn của kết quả phân loại. */
public enum AiSource {
    /** Mô hình ngôn ngữ (Gemini). */
    LLM,
    /** Bộ luật từ khoá — chế độ suy giảm khi LLM không dùng được. */
    RULE,
    /** Lấy lại kết quả LLM đã có trong cache. */
    CACHE
}
