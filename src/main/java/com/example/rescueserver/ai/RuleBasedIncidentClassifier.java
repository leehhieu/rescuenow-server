package com.example.rescueserver.ai;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.example.rescueserver.ai.KeywordDictionary.Keyword;
import com.example.rescueserver.ai.TextNormalizer.NormalizedText;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;

/**
 * Bộ phân loại theo luật từ khoá ({@code source = RULE}) — chạy khi LLM lỗi / chậm / chưa cấu hình (NFR-05).
 * Không gọi mạng, không ném lỗi, xử lý trong vài mili-giây.
 *
 * <ul>
 *   <li>Điểm mỗi loại = tổng trọng số các cụm khớp; loại = điểm cao nhất, hoà thì theo {@link #TIE_BREAK}; không
 *       khớp gì → {@code OTHER}. Điểm cao nhất &lt; 2 mà có triệu chứng chung ("không nổ máy", "xe bị ngập nước") →
 *       {@code ENGINE}. Có dấu hiệu tai nạn (điểm ≥ 2) thì luôn là {@code ACCIDENT} (labeling-guide mục 2).</li>
 *   <li>Độ tin cậy: không khớp → 0.3; có khớp → {@code 0.5 + 0.4 × (nhất − nhì) / nhất} ∈ [0.5; 0.9]. Mô tả lẫn hai
 *       loại ngang nhau → 0.5 &lt; ngưỡng 0.6 → app bắt người dùng tự chọn (BR-10). Chỉ khớp một từ yếu → ≤ 0.55.</li>
 *   <li>Mức khẩn cấp: CRITICAL nếu có tín hiệu nguy hiểm tính mạng; HIGH nếu là tai nạn hoặc có tín hiệu nguy hiểm vị
 *       trí / hoàn cảnh; LOW nếu người dùng nói không gấp; còn lại theo mặc định của loại.</li>
 * </ul>
 */
public class RuleBasedIncidentClassifier implements IncidentClassifier {

    public static final double NO_MATCH_CONFIDENCE = 0.3;
    /** Chỉ khớp đúng một từ yếu (trọng số 1) → độ tin cậy tối đa 0.55 (&lt; ngưỡng 0.6) để người dùng tự xác nhận. */
    static final double WEAK_EVIDENCE_CONFIDENCE = 0.55;
    /** Từ điểm này trở lên là đã có cụm nêu rõ sự cố, không xét triệu chứng chung nữa. */
    static final int CLEAR_EVIDENCE_SCORE = 2;
    /** Điểm tai nạn tối thiểu để ưu tiên ACCIDENT hơn loại có điểm cao hơn. */
    static final int ACCIDENT_OVERRIDE_SCORE = 2;

    /** Thứ tự ưu tiên khi hoà điểm: loại nguy hiểm hơn đứng trước. */
    static final List<IncidentCategory> TIE_BREAK = List.of(
            IncidentCategory.ACCIDENT, IncidentCategory.ENGINE, IncidentCategory.BATTERY,
            IncidentCategory.TIRE, IncidentCategory.FUEL, IncidentCategory.LOCKOUT);

    private static final List<Keyword> TIRE_REPLACE_HINTS = List.of(
            new Keyword("nổ", "nổ", 1, true), new Keyword("vỡ", "vỡ", 1, true),
            new Keyword("rách", "rách", 1, true), new Keyword("nổ lốp", "no lop", 1, false),
            new Keyword("vỡ lốp", "vo lop", 1, false), new Keyword("rách lốp", "rach lop", 1, false),
            new Keyword("thay lốp", "thay lop", 1, false));
    private static final List<Keyword> BATTERY_REPLACE_HINTS = List.of(
            new Keyword("thay bình", "thay binh", 1, false), new Keyword("bình hỏng", "binh hong", 1, false),
            new Keyword("hỏng bình", "hong binh", 1, false), new Keyword("thay ắc quy", "thay ac quy", 1, false),
            new Keyword("phồng", "phong", 1, false));

    @Override
    public ClassificationResult classify(ClassificationInput input) {
        NormalizedText text = TextNormalizer.normalize(input.description());

        IncidentCategory best = IncidentCategory.OTHER;
        int bestScore = 0;
        int secondScore = 0;
        List<Keyword> bestMatches = List.of();
        for (IncidentCategory category : TIE_BREAK) {
            List<Keyword> found = KeywordDictionary.matches(text, KeywordDictionary.keywords(category));
            int score = found.stream().mapToInt(Keyword::weight).sum();
            if (score > bestScore) {
                secondScore = bestScore;
                bestScore = score;
                best = category;
                bestMatches = found;
            } else if (score > secondScore) {
                secondScore = score;
            }
        }
        // Chưa cụm nào nêu rõ sự cố → xét tới triệu chứng chung ("không nổ máy", "xe bị ngập nước")
        List<Keyword> symptoms = KeywordDictionary.matches(text, KeywordDictionary.GENERAL_ENGINE_SYMPTOMS);
        if (bestScore < CLEAR_EVIDENCE_SCORE && !symptoms.isEmpty()) {
            secondScore = best == IncidentCategory.ENGINE ? secondScore : bestScore;
            bestScore = symptoms.stream().mapToInt(Keyword::weight).sum();
            best = IncidentCategory.ENGINE;
            bestMatches = symptoms;
        }
        // Hướng dẫn gán nhãn: mô tả có tai nạn / va chạm thì là ACCIDENT dù kèm sự cố khác (chết máy, hỏng lốp…)
        List<Keyword> accident = KeywordDictionary.matches(text,
                KeywordDictionary.keywords(IncidentCategory.ACCIDENT));
        int accidentScore = accident.stream().mapToInt(Keyword::weight).sum();
        if (best != IncidentCategory.ACCIDENT && accidentScore >= ACCIDENT_OVERRIDE_SCORE) {
            secondScore = bestScore;
            bestScore = accidentScore;
            best = IncidentCategory.ACCIDENT;
            bestMatches = accident;
        }
        double confidence = confidence(bestScore, secondScore);

        List<Keyword> evidence = new ArrayList<>(bestMatches);
        Urgency urgency = urgency(text, best, evidence);

        return new ClassificationResult(best, urgency, services(text, best), round2(confidence),
                explanation(evidence), AiSource.RULE, null);
    }

    /**
     * Không khớp → 0.3; có khớp → {@code 0.5 + 0.4 × (nhất − nhì) / nhất} ∈ [0.5; 0.9]; chỉ có bằng chứng yếu (điểm 1)
     * → tối đa 0.55.
     */
    static double confidence(int bestScore, int secondScore) {
        if (bestScore == 0) {
            return NO_MATCH_CONFIDENCE;
        }
        double value = 0.5 + 0.4 * Math.max(0, bestScore - secondScore) / bestScore;
        return bestScore == 1 ? Math.min(value, WEAK_EVIDENCE_CONFIDENCE) : value;
    }

    private static Urgency urgency(NormalizedText text, IncidentCategory category, List<Keyword> evidence) {
        List<Keyword> critical = KeywordDictionary.criticalSignals(text);
        if (!critical.isEmpty()) {
            evidence.addAll(critical);
            return Urgency.CRITICAL;
        }
        List<Keyword> high = KeywordDictionary.matches(text, KeywordDictionary.HIGH_SIGNALS);
        if (category == IncidentCategory.ACCIDENT || !high.isEmpty()) {
            evidence.addAll(high);
            return Urgency.HIGH;
        }
        List<Keyword> low = KeywordDictionary.matches(text, KeywordDictionary.LOW_SIGNALS);
        if (!low.isEmpty()) {
            evidence.addAll(low);
            return Urgency.LOW;
        }
        return category.defaultUrgency();
    }

    static List<ServiceCode> services(NormalizedText text, IncidentCategory category) {
        List<ServiceCode> services = new ArrayList<>(category.defaultServices());
        if (category == IncidentCategory.TIRE && !KeywordDictionary.matches(text, TIRE_REPLACE_HINTS).isEmpty()) {
            moveToFront(services, ServiceCode.TIRE_REPLACE);
        }
        if (category == IncidentCategory.BATTERY
                && !KeywordDictionary.matches(text, BATTERY_REPLACE_HINTS).isEmpty()) {
            moveToFront(services, ServiceCode.BATTERY_REPLACE);
        }
        return services;
    }

    private static void moveToFront(List<ServiceCode> services, ServiceCode code) {
        services.remove(code);
        services.addFirst(code);
    }

    private static String explanation(List<Keyword> evidence) {
        if (evidence.isEmpty()) {
            return "Không nhận ra từ khoá quen thuộc — vui lòng tự chọn loại sự cố";
        }
        Set<String> labels = new LinkedHashSet<>();
        for (Keyword keyword : evidence) {
            // bỏ nhãn đã nằm trong nhãn dài hơn ("lốp" khi đã có "thủng lốp")
            boolean covered = evidence.stream().anyMatch(other -> other != keyword
                    && other.label().length() > keyword.label().length()
                    && other.label().contains(keyword.label()));
            if (!covered) {
                labels.add("«" + keyword.label() + "»");
            }
        }
        return "Nhận diện theo từ khoá: " + String.join(", ", labels);
    }

    private static double round2(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
