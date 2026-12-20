package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decorator dự phòng cho truy xuất (cùng mẫu với {@code FallbackIncidentClassifier}): thử {@code primary}
 * (embedding); lỗi bất kỳ <b>hoặc</b> không có đoạn nào đủ gần → {@code fallback} (từ khoá). Không ném lỗi ra ngoài.
 */
public class FallbackRetriever implements KnowledgeRetriever {

    private static final Logger log = LoggerFactory.getLogger(FallbackRetriever.class);

    private final KnowledgeRetriever primary;
    private final KnowledgeRetriever fallback;

    public FallbackRetriever(KnowledgeRetriever primary, KnowledgeRetriever fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public Retrieval retrieve(Query query) {
        try {
            Retrieval result = primary.retrieve(query);
            if (!result.chunks().isEmpty()) {
                return result;
            }
        } catch (LlmUnavailableException e) {
            if (e.reason() != FallbackReason.LLM_DISABLED) {
                log.warn("Truy xuất embedding lỗi ({}): {} — dùng từ khoá", e.reason(), e.getMessage());
            }
        } catch (RuntimeException e) {
            log.error("Lỗi không lường trước khi truy xuất embedding — dùng từ khoá", e);
        }
        try {
            return fallback.retrieve(query);
        } catch (RuntimeException e) {
            log.error("Truy xuất từ khoá cũng lỗi — trả lời không kèm tài liệu", e);
            return Retrieval.none();
        }
    }
}
