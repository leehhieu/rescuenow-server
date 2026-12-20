package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.ClassificationInput;
import com.example.rescueserver.ai.ClassificationResult;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.KeywordDictionary;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import java.util.List;

/**
 * Chế độ cơ bản của trợ lý (fallback bắt buộc theo đề) khi LLM lỗi / chậm / hết hạn mức / chưa cấu hình: bộ luật từ
 * khoá có sẵn phân loại toàn bộ tin của người dùng, lời đáp là câu mẫu ghép từ đoạn hướng dẫn khớp nhất. Người dùng
 * vẫn nhận được số khẩn cấp, hướng dẫn và thẻ công ty (NFR-05). Không bao giờ ném lỗi.
 */
public class FallbackAssistant {

    static final String BASIC_MODE = "Trợ lý đang ở chế độ cơ bản (AI tạm thời không khả dụng), câu trả lời dựa trên "
            + "hướng dẫn có sẵn.";
    static final String REFERENCE_NOTE = "Hướng dẫn chỉ mang tính tham khảo.";
    static final String CHOOSE_COMPANY = "Bạn có thể chọn đội cứu hộ trong danh sách bên dưới.";
    static final String ASK_MORE = "Bạn mô tả rõ hơn giúp mình: xe bị gì (lốp, máy, ắc quy, xăng, chìa khoá...), "
            + "xe còn nổ máy không, bạn đã ở nơi an toàn chưa?";
    static final String OFF_TOPIC = "Mình chỉ hỗ trợ sự cố xe trên đường. Bạn hãy mô tả sự cố (vd: xe thủng lốp, "
            + "không nổ máy, hết xăng) để mình hướng dẫn và gợi ý đội cứu hộ gần nhất.";

    private final RuleBasedIncidentClassifier ruleClassifier;
    private final double lowConfidenceThreshold;

    public FallbackAssistant(RuleBasedIncidentClassifier ruleClassifier, double lowConfidenceThreshold) {
        this.ruleClassifier = ruleClassifier;
        this.lowConfidenceThreshold = lowConfidenceThreshold;
    }

    public AssistantDecision reply(AssistantInput input, List<KnowledgeChunk> chunks, FallbackReason reason) {
        ClassificationResult rule = ruleClassifier.classify(
                new ClassificationInput(input.allUserText(), input.vehicleType()));
        boolean danger = !KeywordDictionary.criticalSignals(TextNormalizer.normalize(input.allUserText())).isEmpty();
        boolean relevant = danger || rule.confidence() > RuleBasedIncidentClassifier.NO_MATCH_CONFIDENCE
                || !chunks.isEmpty();
        Urgency urgency = danger ? Urgency.CRITICAL : rule.urgency();
        ServiceCode service = rule.suggestedServices().isEmpty()
                ? rule.category().defaultServices().getFirst() : rule.suggestedServices().getFirst();
        double confidence = relevant ? rule.confidence() : 0;

        StringBuilder reply = new StringBuilder(BASIC_MODE);
        if (urgency == Urgency.CRITICAL) {
            reply.append('\n').append(AssistantPostProcessor.EMERGENCY_LINE);
        }
        List<String> sourceIds = List.of();
        if (!chunks.isEmpty()) {
            KnowledgeChunk best = chunks.getFirst();
            reply.append("\n\n").append(best.title()).append(":\n").append(best.text())
                    .append("\n\n").append(REFERENCE_NOTE);
            sourceIds = List.of(best.id());
        }
        if (!relevant) {
            reply.append('\n').append(OFF_TOPIC);
        } else if (confidence < lowConfidenceThreshold) {
            reply.append('\n').append(ASK_MORE);
        } else {
            reply.append('\n').append(CHOOSE_COMPANY);
        }
        return new AssistantDecision(reply.toString(), relevant,
                relevant ? rule.category() : com.example.rescueserver.common.domain.IncidentCategory.OTHER,
                urgency, service, confidence, relevant, sourceIds, AiSource.RULE, reason);
    }
}
