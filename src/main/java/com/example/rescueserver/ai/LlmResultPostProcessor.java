package com.example.rescueserver.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.example.rescueserver.ai.TextNormalizer.NormalizedText;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Hậu xử lý chuỗi JSON do LLM trả về thành {@link ClassificationResult} ({@code source = LLM}). Không tin đầu ra của
 * mô hình: kiểm schema, lọc giá trị lạ, và áp <b>chốt an toàn</b> — mô tả có dấu hiệu nguy hiểm tính mạng mà LLM
 * đánh mức thấp hơn thì nâng lên {@code CRITICAL}.
 */
public class LlmResultPostProcessor {

    static final int MAX_EXPLANATION = 300;
    static final String ESCALATION_NOTE = "Đã nâng mức khẩn cấp do mô tả có dấu hiệu nguy hiểm.";

    private final ObjectMapper objectMapper;

    public LlmResultPostProcessor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public ClassificationResult process(String raw, ClassificationInput input) {
        JsonNode root = parse(stripFences(raw));

        IncidentCategory category = enumField(root, "category", IncidentCategory.class);
        Urgency urgency = enumField(root, "urgency", Urgency.class);
        double confidence = confidence(root);
        String explanation = explanation(root);
        List<ServiceCode> services = services(root, category);

        NormalizedText text = TextNormalizer.normalize(input.description());
        if (urgency != Urgency.CRITICAL && !KeywordDictionary.criticalSignals(text).isEmpty()) {
            urgency = Urgency.CRITICAL;
            explanation = explanation + " " + ESCALATION_NOTE;
        }
        return new ClassificationResult(category, urgency, services, confidence, explanation, AiSource.LLM, null);
    }

    /** Bỏ rào Markdown ```json … ``` nếu mô hình lỡ bọc kết quả. */
    public static String stripFences(String raw) {
        if (raw == null) {
            return "";
        }
        String text = raw.trim();
        if (text.startsWith("```")) {
            int firstNewline = text.indexOf('\n');
            text = firstNewline < 0 ? "" : text.substring(firstNewline + 1);
            int closing = text.lastIndexOf("```");
            if (closing >= 0) {
                text = text.substring(0, closing);
            }
        }
        return text.trim();
    }

    private JsonNode parse(String json) {
        try {
            JsonNode root = objectMapper.readTree(json);
            if (root == null || !root.isObject()) {
                throw invalid("Kết quả LLM không phải đối tượng JSON");
            }
            return root;
        } catch (JacksonException e) {
            throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Kết quả LLM không phải JSON", e);
        }
    }

    private static <E extends Enum<E>> E enumField(JsonNode root, String field, Class<E> type) {
        JsonNode node = root.get(field);
        if (node == null || !node.isString()) {
            throw invalid("Thiếu trường " + field);
        }
        try {
            return Enum.valueOf(type, node.stringValue().trim().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid("Giá trị " + field + " không hợp lệ: " + node.stringValue());
        }
    }

    private static double confidence(JsonNode root) {
        JsonNode node = root.get("confidence");
        if (node == null || !node.isNumber()) {
            throw invalid("Thiếu trường confidence");
        }
        double value = node.doubleValue();
        if (Double.isNaN(value) || value < 0 || value > 1) {
            throw invalid("confidence ngoài [0;1]: " + value);
        }
        return value;
    }

    private static String explanation(JsonNode root) {
        JsonNode node = root.get("explanation");
        if (node == null || !node.isString() || node.stringValue().isBlank()) {
            throw invalid("Thiếu trường explanation");
        }
        return truncate(node.stringValue().trim(), MAX_EXPLANATION);
    }

    /** Lọc mã lạ, bỏ trùng, giữ thứ tự; rỗng thì dùng bảng mặc định của loại. */
    private static List<ServiceCode> services(JsonNode root, IncidentCategory category) {
        JsonNode node = root.get("suggestedServices");
        if (node == null || !node.isArray()) {
            throw invalid("Thiếu trường suggestedServices");
        }
        Set<ServiceCode> services = new LinkedHashSet<>();
        for (JsonNode item : node) {
            if (!item.isString()) {
                continue;
            }
            try {
                services.add(ServiceCode.valueOf(item.stringValue().trim().toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException ignored) {
                // mã dịch vụ lạ: bỏ qua
            }
        }
        return services.isEmpty() ? category.defaultServices() : new ArrayList<>(services);
    }

    private static String truncate(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max);
    }

    private static LlmUnavailableException invalid(String message) {
        return new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, message);
    }
}
