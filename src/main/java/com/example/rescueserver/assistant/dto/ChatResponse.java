package com.example.rescueserver.assistant.dto;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.matching.dto.MatchDto;
import java.util.List;

/**
 * Lời đáp một lượt chat (UC-17).
 *
 * @param source           {@code LLM} hoặc {@code RULE} (trả lời không qua LLM)
 * @param basicMode        chế độ cơ bản: LLM lỗi / chưa cấu hình → app hiện nhãn; {@code false} khi server chủ động
 *                         không gọi LLM vì tin quá ngắn (ADR-022)
 * @param emergency        có dấu hiệu nguy hiểm → app hiện băng 113/114/115 trước tiên
 * @param suggestion       {@code null} khi tin nhắn không nói về sự cố xe
 * @param companies        thẻ đội cứu hộ lấy từ CSDL qua ghép nối (BR-03), rỗng nếu không có hoặc chưa đủ thông tin
 * @param classificationId tham chiếu cho {@code POST /api/requests} khi người dùng gửi yêu cầu từ thẻ công ty;
 *                         {@code null} khi không có phân loại
 */
public record ChatResponse(
        String reply,
        AiSource source,
        boolean basicMode,
        boolean emergency,
        List<AssistantAction> actions,
        SuggestionDto suggestion,
        List<MatchDto> companies,
        List<SourceDto> sources,
        Long classificationId) {
}
