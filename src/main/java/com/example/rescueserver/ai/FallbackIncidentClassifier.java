package com.example.rescueserver.ai;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.example.rescueserver.common.domain.IncidentCategory;

/**
 * Decorator dự phòng: thử {@code primary} (LLM); lỗi bất kỳ → kết quả của {@code fallback} (luật) kèm
 * {@link FallbackReason}. <b>Không bao giờ ném lỗi ra ngoài</b> — luồng tạo yêu cầu không bị chặn vì AI (NFR-05).
 */
public class FallbackIncidentClassifier implements IncidentClassifier {

    private static final Logger log = LoggerFactory.getLogger(FallbackIncidentClassifier.class);

    private final IncidentClassifier primary;
    private final IncidentClassifier fallback;

    public FallbackIncidentClassifier(IncidentClassifier primary, IncidentClassifier fallback) {
        this.primary = primary;
        this.fallback = fallback;
    }

    @Override
    public ClassificationResult classify(ClassificationInput input) {
        try {
            return primary.classify(input);
        } catch (LlmUnavailableException e) {
            if (e.reason() != FallbackReason.LLM_DISABLED) {
                log.warn("LLM không dùng được ({}): {} — chuyển sang luật", e.reason(), e.getMessage());
            }
            return useFallback(input, e.reason());
        } catch (RuntimeException e) {
            log.error("Lỗi không lường trước khi gọi LLM — chuyển sang luật", e);
            return useFallback(input, FallbackReason.UNEXPECTED_ERROR);
        }
    }

    private ClassificationResult useFallback(ClassificationInput input, FallbackReason reason) {
        try {
            return fallback.classify(input).withFallbackReason(reason);
        } catch (RuntimeException e) {
            log.error("Bộ luật cũng lỗi — trả kết quả mặc định để người dùng tự chọn", e);
            IncidentCategory other = IncidentCategory.OTHER;
            return new ClassificationResult(other, other.defaultUrgency(), List.copyOf(other.defaultServices()), 0.0,
                    "Không phân tích được mô tả — vui lòng tự chọn loại sự cố", AiSource.RULE, reason);
        }
    }
}
