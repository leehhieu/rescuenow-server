package com.example.rescueserver.assistant.dto;

/** Việc app nên làm kèm lời đáp — do server suy ra từ kết quả phân loại, LLM không tự chọn. */
public enum AssistantAction {
    /** Hiện thẻ đội cứu hộ phù hợp (đủ loại xe, dịch vụ, vị trí và độ tin cậy ≥ ngưỡng). */
    SHOW_COMPANIES,
    /** Hiện băng số khẩn cấp 113/114/115 ở đầu (mức {@code CRITICAL}). */
    CALL_EMERGENCY,
    /** Độ tin cậy thấp: hỏi thêm thông tin trước khi gợi ý dịch vụ (BR-10). */
    ASK_MORE
}
