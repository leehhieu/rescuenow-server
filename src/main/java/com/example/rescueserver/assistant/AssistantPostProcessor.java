package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.KeywordDictionary;
import com.example.rescueserver.ai.LlmResultPostProcessor;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.Locale;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Hậu xử lý JSON của LLM cho một lượt chat — không tin đầu ra của mô hình:
 * <ul>
 *   <li>kiểm schema, giá trị enum lạ → {@code INVALID_RESPONSE} (chuyển sang chế độ cơ bản);</li>
 *   <li>chốt an toàn: tin nhắn người dùng có dấu hiệu nguy hiểm mà LLM đánh thấp → ép {@code CRITICAL} và thêm câu
 *       số khẩn cấp lên đầu nếu lời đáp chưa có;</li>
 *   <li>xoá chuỗi giống SĐT trong lời đáp (công ty chỉ hiện bằng thẻ từ CSDL), cắt độ dài;</li>
 *   <li>chỉ giữ {@code sources} là đoạn thật sự được truy xuất; lạc đề → {@code OTHER}, độ tin cậy 0.</li>
 * </ul>
 */
public class AssistantPostProcessor {

    static final int MAX_REPLY = 1500;
    static final String EMERGENCY_LINE =
            "Có dấu hiệu nguy hiểm: hãy gọi ngay 115 (cấp cứu), 114 (cứu hoả) hoặc 113 (công an) trước.";

    private final ObjectMapper objectMapper;

    public AssistantPostProcessor(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public AssistantDecision process(String raw, AssistantInput input, List<KnowledgeChunk> retrieved) {
        JsonNode root = parse(LlmResultPostProcessor.stripFences(raw));

        String reply = text(root, "reply");
        boolean relevant = bool(root, "relevant");
        IncidentCategory category = enumField(root, "category", IncidentCategory.class);
        Urgency urgency = enumField(root, "urgency", Urgency.class);
        ServiceCode serviceCode = enumField(root, "serviceCode", ServiceCode.class);
        double confidence = confidence(root);
        boolean needsRescue = bool(root, "needsRescue");
        List<String> sourceIds = sources(root, retrieved);

        boolean danger = !KeywordDictionary.criticalSignals(TextNormalizer.normalize(input.allUserText())).isEmpty();
        if (danger) {
            relevant = true;
            urgency = Urgency.CRITICAL;
        }
        if (!relevant) {
            category = IncidentCategory.OTHER;
            urgency = IncidentCategory.OTHER.defaultUrgency();
            confidence = 0;
            needsRescue = false;
        }
        reply = breakNumberedSteps(PiiMasker.stripPhones(reply));
        if (urgency == Urgency.CRITICAL && !mentionsEmergencyNumber(reply)) {
            reply = EMERGENCY_LINE + "\n" + reply;
        }
        return new AssistantDecision(truncate(reply), relevant, category, urgency, serviceCode, confidence,
                needsRescue, sourceIds, AiSource.LLM, null);
    }

    static boolean mentionsEmergencyNumber(String reply) {
        return reply.contains("113") || reply.contains("114") || reply.contains("115");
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

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isString() || node.stringValue().isBlank()) {
            throw invalid("Thiếu trường " + field);
        }
        return node.stringValue().trim();
    }

    private static boolean bool(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isBoolean()) {
            throw invalid("Thiếu trường " + field);
        }
        return node.booleanValue();
    }

    private static <E extends Enum<E>> E enumField(JsonNode root, String field, Class<E> type) {
        String value = text(root, field);
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw invalid("Giá trị " + field + " không hợp lệ: " + value);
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

    /** Chỉ giữ id có trong các đoạn đã truy xuất (LLM có thể bịa id), bỏ trùng, giữ thứ tự. */
    private static List<String> sources(JsonNode root, List<KnowledgeChunk> retrieved) {
        JsonNode node = root.get("sources");
        if (node == null || !node.isArray()) {
            throw invalid("Thiếu trường sources");
        }
        Set<String> allowed = new LinkedHashSet<>(retrieved.stream().map(KnowledgeChunk::id).toList());
        Set<String> ids = new LinkedHashSet<>();
        for (JsonNode item : node) {
            if (item.isString() && allowed.contains(item.stringValue().trim())) {
                ids.add(item.stringValue().trim());
            }
        }
        return new ArrayList<>(ids);
    }

    private static String truncate(String text) {
        return text.length() <= MAX_REPLY ? text : text.substring(0, MAX_REPLY);
    }

    private static LlmUnavailableException invalid(String message) {
        return new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, message);
    }

    /**
     * Mệnh đề nhắc "chọn đội cứu hộ trong danh sách bên dưới" (do LLM viết hoặc câu mẫu chế độ cơ bản): nhóm 1 là dấu
     * phẩy nối với mệnh đề trước (vd "Hướng dẫn chỉ mang tính tham khảo, bạn có thể chọn…") để giữ lại mệnh đề đó.
     */
    private static final Pattern COMPANY_HINT = Pattern.compile(
            "([,;]\\s*)?[^.!?\\n,;]*danh sách bên dưới[^.!?\\n]*[.!?]?", Pattern.CASE_INSENSITIVE);

    static final String NO_COMPANY = "Hiện chưa tìm thấy đội cứu hộ phù hợp quanh vị trí bạn chọn; "
            + "bạn có thể đổi vị trí hoặc thử lại sau.";

    /**
     * Lời đáp phải khớp với thứ ứng dụng hiển thị: không có thẻ công ty thì bỏ câu nhắc "danh sách bên dưới" (LLM
     * đôi khi viết cả khi lạc đề hay còn hỏi thêm); cần cứu hộ mà không công ty nào thoả BR-03 thì nói rõ.
     */
    public static String alignCompanyHint(String reply, boolean wantedCompanies, boolean hasCompanies) {
        if (hasCompanies) {
            return reply;
        }
        Matcher m = COMPANY_HINT.matcher(reply);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, m.group(1) != null ? "." : "");
        }
        m.appendTail(out);
        String cleaned = out.toString().replaceAll("[ \\t]{2,}", " ").replaceAll("[ \\t]+\\n", "\n").strip();
        return wantedCompanies ? (cleaned + "\n\n" + NO_COMPANY).strip() : cleaned;
    }

    /** " 2. " giữa câu (bước đánh số LLM viết liền một đoạn) — không khớp số thập phân "2,5" hay "1.500". */
    private static final Pattern INLINE_STEP = Pattern.compile("(?<=\\S)[ \\t]+(?=(?:[1-9]|1[0-9])\\. \\S)");

    /** Mỗi bước "1.", "2."… một dòng để app hiện thành danh sách dễ đọc. */
    static String breakNumberedSteps(String reply) {
        return INLINE_STEP.matcher(reply).replaceAll("\n");
    }
}
