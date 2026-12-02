package com.example.rescueserver.ai;

/**
 * Adapter tới một dịch vụ LLM: nhận {@link LlmPrompt}, trả <b>chuỗi JSON</b> mô hình sinh ra. Lỗi gì cũng ném
 * {@link LlmUnavailableException} kèm {@link FallbackReason} — lớp gọi không cần biết chi tiết HTTP của từng hãng.
 * Đổi nhà cung cấp chỉ cần thêm một cài đặt mới.
 */
public interface LlmClient {

    String complete(LlmPrompt prompt);
}
