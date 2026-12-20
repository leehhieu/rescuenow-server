package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.assistant.dto.AssistantAction;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import java.util.ArrayList;
import java.util.List;

/**
 * Kết quả một lượt của trợ lý (từ LLM sau hậu xử lý, hoặc từ chế độ cơ bản).
 *
 * @param relevant    tin nhắn có nói về sự cố xe / an toàn giao thông không
 * @param needsRescue người dùng cần đội cứu hộ tới
 * @param sourceIds   id các đoạn hướng dẫn đã dùng (đã lọc, chỉ gồm đoạn thực sự được truy xuất)
 */
public record AssistantDecision(
        String reply,
        boolean relevant,
        IncidentCategory category,
        Urgency urgency,
        ServiceCode serviceCode,
        double confidence,
        boolean needsRescue,
        List<String> sourceIds,
        AiSource source,
        FallbackReason fallbackReason) {

    public AssistantDecision {
        sourceIds = List.copyOf(sourceIds);
    }

    public boolean emergency() {
        return urgency == Urgency.CRITICAL;
    }

    public boolean lowConfidence(double threshold) {
        return confidence < threshold;
    }

    /**
     * Luật chọn hành động (nằm ở code để kiểm được): nguy hiểm → số khẩn cấp; liên quan + độ tin cậy thấp → hỏi thêm
     * (BR-10, không tự chọn dịch vụ); liên quan + cần cứu hộ + đủ tin cậy → hiện công ty.
     */
    public List<AssistantAction> actions(double threshold) {
        List<AssistantAction> actions = new ArrayList<>();
        if (emergency()) {
            actions.add(AssistantAction.CALL_EMERGENCY);
        }
        if (relevant && lowConfidence(threshold)) {
            actions.add(AssistantAction.ASK_MORE);
        } else if (relevant && needsRescue) {
            actions.add(AssistantAction.SHOW_COMPANIES);
        }
        return List.copyOf(actions);
    }
}
