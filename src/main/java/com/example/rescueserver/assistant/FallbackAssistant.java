package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.ClassificationInput;
import com.example.rescueserver.ai.ClassificationResult;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.KeywordDictionary;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.ai.TextNormalizer.NormalizedText;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import java.util.Comparator;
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
    static final String TOO_SHORT = "Tin nhắn hơi ngắn nên mình chưa rõ sự cố. " + ASK_MORE
            + "\nNếu đang nguy hiểm, hãy gọi ngay 115 (cấp cứu), 114 (cứu hoả) hoặc 113 (công an).";
    static final String OFF_TOPIC = "Mình chỉ hỗ trợ sự cố xe trên đường. Bạn hãy mô tả sự cố (vd: xe thủng lốp, "
            + "không nổ máy, hết xăng) để mình hướng dẫn và gợi ý đội cứu hộ gần nhất.";

    private final RuleBasedIncidentClassifier ruleClassifier;
    private final double lowConfidenceThreshold;

    public FallbackAssistant(RuleBasedIncidentClassifier ruleClassifier, double lowConfidenceThreshold) {
        this.ruleClassifier = ruleClassifier;
        this.lowConfidenceThreshold = lowConfidenceThreshold;
    }

    /**
     * Tin quá ngắn: hỏi thêm mà không cần LLM (ADR-022). {@code fallbackReason = null} vì AI không hỏng — app không hiện
     * nhãn "chế độ cơ bản" và lượt này không tính vào tỉ lệ fallback.
     */
    public AssistantDecision askForDetail(ClassificationResult rule) {
        return new AssistantDecision(TOO_SHORT, true, rule.category(), rule.urgency(),
                rule.category().defaultServices().getFirst(), rule.confidence(), false, List.of(), AiSource.RULE, null);
    }

    public AssistantDecision reply(AssistantInput input, List<KnowledgeChunk> chunks, FallbackReason reason) {
        ClassificationResult rule = ruleClassifier.classify(
                new ClassificationInput(input.allUserText(), input.vehicleType()));
        NormalizedText text = TextNormalizer.normalize(input.allUserText());
        boolean danger = !KeywordDictionary.criticalSignals(text).isEmpty();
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
            KnowledgeChunk best = urgency == Urgency.CRITICAL ? bestForDanger(chunks, text) : chunks.getFirst();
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

    /**
     * Ca nguy hiểm: chọn đoạn trùng nhiều từ khoá với tin nhắn nhất, bằng điểm thì giữ thứ tự truy xuất. Không theo thẳng
     * thứ tự embedding vì vector không phân biệt được phủ định — "có người bị thương" gần nhất với đoạn "không ai bị
     * thương", và ở chế độ cơ bản không còn LLM đọc hiểu để loại đoạn sai (lỗi #27).
     */
    private static KnowledgeChunk bestForDanger(List<KnowledgeChunk> chunks, NormalizedText text) {
        return chunks.stream()
                .max(Comparator.comparingInt((KnowledgeChunk chunk) -> KeywordRetriever.keywordScore(chunk, text)))
                .orElseThrow();
    }
}
