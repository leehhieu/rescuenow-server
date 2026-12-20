package com.example.rescueserver.ai;

/** Kênh tạo ra một lần phân loại (cột {@code channel} của log). Bản ghi cũ trước P14 để {@code null} = {@code FORM}. */
public enum AiChannel {
    /** Bước "Phân tích AI" trong form tạo yêu cầu ({@code POST /api/requests/classify}). */
    FORM,
    /** Một lượt trò chuyện với trợ lý AI ({@code POST /api/assistant/chat}, UC-17). */
    CHAT
}
