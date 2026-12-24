package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.ClassificationInput;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmClient;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import com.example.rescueserver.common.domain.Urgency;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lõi một lượt chat, không phụ thuộc Spring hay CSDL (service và bộ đánh giá {@code ai-eval} dùng chung): truy xuất
 * đoạn hướng dẫn → một lời gọi LLM → hậu xử lý; LLM lỗi gì cũng chuyển sang {@link FallbackAssistant}. Không bao giờ
 * ném lỗi vì AI (NFR-05). Tin quá ngắn, không khớp từ khoá nào thì hỏi thêm ngay, không gọi LLM / embedding (ADR-022).
 */
public class AssistantEngine {

    private static final Logger log = LoggerFactory.getLogger(AssistantEngine.class);

    /** Kết quả một lượt: quyết định của trợ lý và các đoạn đã truy xuất. */
    public record Answer(AssistantDecision decision, KnowledgeRetriever.Retrieval retrieval) {
    }

    private final KnowledgeRetriever retriever;
    private final AssistantPromptBuilder promptBuilder;
    private final AssistantPostProcessor postProcessor;
    private final FallbackAssistant fallbackAssistant;
    private final RuleBasedIncidentClassifier ruleClassifier;
    private final LlmClient llmClient;
    private final int topK;

    public AssistantEngine(KnowledgeRetriever retriever, AssistantPromptBuilder promptBuilder,
                           AssistantPostProcessor postProcessor, FallbackAssistant fallbackAssistant,
                           RuleBasedIncidentClassifier ruleClassifier, LlmClient llmClient, int topK) {
        this.retriever = retriever;
        this.promptBuilder = promptBuilder;
        this.postProcessor = postProcessor;
        this.fallbackAssistant = fallbackAssistant;
        this.ruleClassifier = ruleClassifier;
        this.llmClient = llmClient;
        this.topK = topK;
    }

    public Answer answer(AssistantInput input) {
        var ruleGuess = ruleClassifier.classify(new ClassificationInput(input.allUserText(), input.vehicleType()));
        if (input.tooShort() && ruleGuess.confidence() <= RuleBasedIncidentClassifier.NO_MATCH_CONFIDENCE
                && ruleGuess.urgency() != Urgency.CRITICAL) {
            return new Answer(fallbackAssistant.askForDetail(ruleGuess), KnowledgeRetriever.Retrieval.none());
        }
        KnowledgeRetriever.Retrieval retrieval = retriever.retrieve(new KnowledgeRetriever.Query(
                input.retrievalText(), ruleGuess.category(), input.vehicleType(), topK));
        return new Answer(decide(input, retrieval.chunks()), retrieval);
    }

    private AssistantDecision decide(AssistantInput input, List<KnowledgeChunk> chunks) {
        try {
            String raw = llmClient.complete(promptBuilder.build(input, chunks));
            return postProcessor.process(raw, input, chunks);
        } catch (LlmUnavailableException e) {
            if (e.reason() != FallbackReason.LLM_DISABLED) {
                log.warn("Trợ lý: LLM không dùng được ({}): {} — chế độ cơ bản", e.reason(), e.getMessage());
            }
            return fallbackAssistant.reply(input, chunks, e.reason());
        } catch (RuntimeException e) {
            log.error("Trợ lý: lỗi không lường trước khi gọi LLM — chế độ cơ bản", e);
            return fallbackAssistant.reply(input, chunks, FallbackReason.UNEXPECTED_ERROR);
        }
    }
}
