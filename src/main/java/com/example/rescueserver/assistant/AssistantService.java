package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.ai.AiClassificationLogRepository;
import com.example.rescueserver.ai.AiProperties;
import com.example.rescueserver.ai.ClassificationInput;
import com.example.rescueserver.ai.ClassificationResult;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmClient;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.assistant.dto.AssistantAction;
import com.example.rescueserver.assistant.dto.ChatRequest;
import com.example.rescueserver.assistant.dto.ChatResponse;
import com.example.rescueserver.assistant.dto.ChatRole;
import com.example.rescueserver.assistant.dto.SourceDto;
import com.example.rescueserver.assistant.dto.SuggestionDto;
import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.common.validation.ValidationMessages;
import com.example.rescueserver.matching.MatchQuery;
import com.example.rescueserver.matching.MatchingService;
import com.example.rescueserver.matching.dto.MatchDto;
import com.example.rescueserver.user.UserRepository;
import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * UC-17: một lượt trò chuyện với trợ lý AI (chatbot RAG). Luồng: che SĐT/biển số → truy xuất đoạn hướng dẫn →
 * <b>một</b> lời gọi LLM (lời đáp + phân loại sự cố) → hậu xử lý an toàn → nếu đủ điều kiện thì ghép nối công ty
 * (BR-03) → ghi log (chỉ hash, không nguyên văn). LLM lỗi gì cũng chuyển sang {@link FallbackAssistant}; endpoint
 * không bao giờ lỗi 5xx vì AI (NFR-05). Phân loại ở đây chính là "AI phân loại sự cố" bắt buộc của đề.
 */
@Service
public class AssistantService {

    private static final Logger log = LoggerFactory.getLogger(AssistantService.class);

    private final KnowledgeRetriever retriever;
    private final KnowledgeBase knowledgeBase;
    private final AssistantPromptBuilder promptBuilder = new AssistantPromptBuilder();
    private final AssistantPostProcessor postProcessor;
    private final FallbackAssistant fallbackAssistant;
    private final RuleBasedIncidentClassifier ruleClassifier;
    private final LlmClient llmClient;
    private final MatchingService matchingService;
    private final AiClassificationLogRepository logRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final AiProperties aiProperties;
    private final AssistantProperties properties;
    private final Clock clock;

    public AssistantService(KnowledgeRetriever retriever, KnowledgeBase knowledgeBase,
                            FallbackAssistant fallbackAssistant, RuleBasedIncidentClassifier ruleClassifier,
                            LlmClient llmClient, MatchingService matchingService,
                            AiClassificationLogRepository logRepository, UserRepository userRepository,
                            ObjectMapper objectMapper, AiProperties aiProperties, AssistantProperties properties,
                            Clock clock) {
        this.retriever = retriever;
        this.knowledgeBase = knowledgeBase;
        this.postProcessor = new AssistantPostProcessor(objectMapper);
        this.fallbackAssistant = fallbackAssistant;
        this.ruleClassifier = ruleClassifier;
        this.llmClient = llmClient;
        this.matchingService = matchingService;
        this.logRepository = logRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.aiProperties = aiProperties;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public ChatResponse chat(CurrentUser user, ChatRequest request) {
        if (request.messages().getLast().role() != ChatRole.USER) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, ValidationMessages.CHAT_LAST_MESSAGE);
        }
        long start = System.nanoTime();
        AssistantInput input = AssistantInput.masked(request.messages(), request.vehicleType());

        ClassificationResult ruleGuess = ruleClassifier.classify(
                new ClassificationInput(input.allUserText(), input.vehicleType()));
        KnowledgeRetriever.Retrieval retrieval = retriever.retrieve(
                new KnowledgeRetriever.Query(input.retrievalText(), ruleGuess.category(), input.vehicleType(),
                        properties.topK()));

        AssistantDecision decision = decide(input, retrieval.chunks());
        double threshold = aiProperties.lowConfidenceThreshold();
        List<AssistantAction> actions = decision.actions(threshold);

        List<MatchDto> companies = actions.contains(AssistantAction.SHOW_COMPANIES)
                ? matchingService.search(new MatchQuery(decision.serviceCode(), request.vehicleType(), request.lat(),
                        request.lng())).stream().limit(properties.maxCompanies()).toList()
                : List.of();
        int latencyMs = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - start) / 1_000_000);

        AiClassificationLog saved = logRepository.save(AiClassificationLog.chat(
                userRepository.getReferenceById(user.id()),
                TextNormalizer.inputHash(input.allUserText(), input.vehicleType()), input.vehicleType(),
                toResult(decision), resultJson(decision, actions, retrieval), latencyMs, retrieval.source(),
                clock.instant()));

        SuggestionDto suggestion = decision.relevant()
                ? new SuggestionDto(decision.category(), decision.urgency(), decision.serviceCode(),
                        request.vehicleType(), decision.confidence(), decision.lowConfidence(threshold))
                : null;
        List<SourceDto> sources = decision.sourceIds().stream()
                .flatMap(id -> knowledgeBase.find(id).stream())
                .map(c -> new SourceDto(c.id(), c.title(), c.source()))
                .toList();
        return new ChatResponse(decision.reply(), decision.source(), decision.emergency(), actions, suggestion,
                companies, sources, decision.relevant() ? saved.getId() : null);
    }

    /** LLM trước; lỗi bất kỳ → chế độ cơ bản kèm lý do. */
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

    private static ClassificationResult toResult(AssistantDecision d) {
        return new ClassificationResult(d.category(), d.urgency(), List.of(d.serviceCode()), d.confidence(),
                d.relevant() ? "Lượt chat với trợ lý AI" : "Lượt chat không nói về sự cố xe", d.source(),
                d.fallbackReason());
    }

    /** Toàn bộ kết quả, không có nội dung tin nhắn hay lời đáp (tối thiểu dữ liệu cá nhân). */
    private String resultJson(AssistantDecision d, List<AssistantAction> actions,
                              KnowledgeRetriever.Retrieval retrieval) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("relevant", d.relevant());
        json.put("category", d.category());
        json.put("urgency", d.urgency());
        json.put("serviceCode", d.serviceCode());
        json.put("confidence", d.confidence());
        json.put("needsRescue", d.needsRescue());
        json.put("actions", actions);
        json.put("sources", d.sourceIds());
        json.put("retrieved", retrieval.chunks().stream().map(KnowledgeChunk::id).toList());
        json.put("retrievalSource", retrieval.source());
        json.put("source", d.source());
        json.put("fallbackReason", d.fallbackReason());
        return objectMapper.writeValueAsString(json);
    }
}
