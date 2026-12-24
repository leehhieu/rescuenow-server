package com.example.rescueserver.ai;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.example.rescueserver.ai.TextNormalizer.NormalizedText;
import com.example.rescueserver.common.domain.IncidentCategory;

/**
 * Từ điển từ khoá của bộ luật: mỗi loại sự cố một danh sách cụm (trọng số 1–3) và các tín hiệu mức khẩn cấp.
 * Cụm khai báo bằng tiếng Việt có dấu (cũng là nhãn hiển thị trong phần giải thích); khi so khớp được chuẩn hoá về
 * dạng không dấu, trừ cụm có cờ {@code requiresDiacritics} — so trên dạng còn dấu vì bỏ dấu sẽ nhập nhằng
 * ("đang cháy" ≠ "đang chạy").
 *
 * <p>Danh sách chỉ được chỉnh theo lỗi trên phần {@code dev} của {@code ai-eval/incidents.csv}.
 */
public final class KeywordDictionary {

    /** Một cụm từ khoá. {@code phrase} là dạng đã chuẩn hoá để so khớp; {@code label} để hiển thị. */
    public record Keyword(String label, String phrase, int weight, boolean requiresDiacritics) {
    }

    /** Từ phủ định đứng ngay trước cụm làm cụm không được tính ("không ai bị thương"). */
    private static final List<String> NEGATIONS = List.of("khong", "khong ai", "chua", "chua ai", "khong co ai");

    private static final Map<IncidentCategory, List<Keyword>> CATEGORY_KEYWORDS = new EnumMap<>(IncidentCategory.class);

    static {
        CATEGORY_KEYWORDS.put(IncidentCategory.TIRE, List.of(
                kw("thủng lốp", 3), kw("thủng săm", 3), kw("xịt lốp", 3), kw("non lốp", 2), kw("nổ lốp", 3),
                kw("lốp xẹp", 3), kw("xẹp lốp", 3), kw("cán đinh", 3), kw("dẫm đinh", 3), kw("vỡ lốp", 3),
                kw("rách lốp", 3), kw("bánh xe xẹp", 2), kw("lốp", 1),
                // thêm sau khi chỉnh trên dev
                kw("non hơi", 2), kw("xẹp", 2), kw("bẹp", 1), kw("săm", 1), kw("đinh", 1)));
        CATEGORY_KEYWORDS.put(IncidentCategory.BATTERY, List.of(
                kw("ắc quy", 3), kw("ắc qui", 3), kw("bình điện", 3), kw("hết điện", 2), kw("hết bình", 3),
                kw("kích bình", 3), kw("câu bình", 3), kw("không đề được", 2), kw("đề không nổ", 2),
                kw("đề không lên", 2), kw("không khởi động", 2),
                // thêm sau khi chỉnh trên dev
                kw("đèn báo ắc quy", 2)));
        CATEGORY_KEYWORDS.put(IncidentCategory.FUEL, List.of(
                kw("hết xăng", 3), kw("hết dầu", 3), kw("cạn xăng", 3), kw("kim xăng", 2), kw("hết nhiên liệu", 3),
                kw("xăng", 1), kw("nhiên liệu", 1),
                // thêm sau khi chỉnh trên dev: lỗi chính tả phổ biến x → s
                kw("hết săng", 3)));
        CATEGORY_KEYWORDS.put(IncidentCategory.ENGINE, List.of(
                kw("chết máy", 3), kw("tắt máy", 1), kw("bốc khói", 2), kw("nóng máy", 2), kw("quá nhiệt", 3),
                kw("kêu lạ", 2), kw("đứt xích", 3), kw("đứt dây curoa", 3), kw("dây curoa", 2), kw("hộp số", 3),
                kw("mất phanh", 3), kw("chảy nhớt", 3), kw("động cơ", 2),
                // thêm sau khi chỉnh trên dev
                kw("nhiệt độ", 2), kw("bốc hơi", 1), kw("dây sên", 3), kw("dây xên", 3), kw("đứt sên", 3),
                kw("giật cục", 2), kw("ống xả", 1), kw("lạch cạch", 1)));
        CATEGORY_KEYWORDS.put(IncidentCategory.ACCIDENT, List.of(
                kw("tai nạn", 3), kw("va chạm", 3), kw("đâm xe", 3), kw("đâm vào", 3), kw("lật xe", 3),
                kw("đâm nhau", 3), kw("bị thương", 2),
                // thêm sau khi chỉnh trên dev
                kw("đâm từ phía sau", 3), kw("húc", 3), kw("quệt", 3), kw("lật", 2), kw("ngã xe", 3),
                kw("tai lạn", 3), kw("va chạn", 3)));
        CATEGORY_KEYWORDS.put(IncidentCategory.LOCKOUT, List.of(
                kw("quên chìa khoá", 3), kw("mất chìa khoá", 3), kw("chìa khoá trong xe", 3),
                kw("khoá trong xe", 3), kw("gãy chìa khoá", 3), kw("không mở được cửa", 3), kw("chìa khoá", 2),
                // thêm sau khi chỉnh trên dev
                kw("khoá cổ", 2), kw("thẻ khoá", 2), kw("cửa xe không mở", 2)));
        CATEGORY_KEYWORDS.put(IncidentCategory.OTHER, List.of());
    }

    /**
     * Cụm chỉ nêu triệu chứng / hoàn cảnh, chưa nói nguyên nhân → {@code ENGINE} (labeling-guide: chết máy không do hết
     * xăng hay ắc quy). Tách khỏi danh sách {@code ENGINE} vì chỉ được xét khi chưa có cụm nào nêu rõ sự cố: "đề không
     * lên, xe không nổ máy" vẫn là {@code BATTERY}. Thêm theo lỗi #18 (chạy tay), không lấy từ phần {@code test}.
     */
    static final List<Keyword> GENERAL_ENGINE_SYMPTOMS = List.of(
            kw("không nổ máy", 2), kw("máy không nổ", 2),
            kw("xe bị ngập nước", 2), kw("xe máy bị ngập nước", 2), kw("ô tô bị ngập nước", 2));

    /** Nguy hiểm tới tính mạng → {@code CRITICAL} (BR-09 dùng mức này để ưu tiên). */
    static final List<Keyword> CRITICAL_SIGNALS = List.of(
            kw("bị thương", 1), kw("chảy máu", 1), kw("bất tỉnh", 1), kw("gãy xương", 1), kw("mắc kẹt", 1),
            kw("bốc cháy", 1), kw("khói đen", 1), kw("mùi khét", 1), kw("đau ngực", 1),
            accentedKw("đang cháy"), accentedKw("xe cháy"), accentedKw("cháy xe"));

    /** Trẻ em + "trong xe" (thường là bị khoá trong xe) → {@code CRITICAL}. */
    static final List<Keyword> CHILD_TERMS = List.of(
            kw("trẻ em", 1), kw("trẻ nhỏ", 1), kw("con nhỏ", 1), kw("em bé", 1));
    static final Keyword INSIDE_CAR = kw("trong xe", 1);

    /** Vị trí / hoàn cảnh nguy hiểm → {@code HIGH}. */
    static final List<Keyword> HIGH_SIGNALS = List.of(
            kw("cao tốc", 1), kw("giữa đường", 1), kw("ngã tư", 1), kw("trên cầu", 1), kw("trong hầm", 1),
            kw("đường ray", 1), kw("đêm khuya", 1), kw("nửa đêm", 1), kw("mưa to", 1), kw("ngập", 1),
            kw("trẻ em", 1), kw("trẻ nhỏ", 1), kw("người già", 1), kw("bà bầu", 1), kw("mất phanh", 1));

    /** Người dùng nói rõ không gấp → {@code LOW} (nếu không có tín hiệu HIGH). */
    static final List<Keyword> LOW_SIGNALS = List.of(
            kw("không gấp", 1), kw("vào lề", 1), kw("gần nhà", 1), kw("trước cửa nhà", 1));

    private KeywordDictionary() {
    }

    public static List<Keyword> keywords(IncidentCategory category) {
        return CATEGORY_KEYWORDS.get(category);
    }

    /** Các cụm trong {@code candidates} có mặt (và không bị phủ định) trong văn bản. */
    public static List<Keyword> matches(NormalizedText text, List<Keyword> candidates) {
        List<Keyword> found = new ArrayList<>();
        for (Keyword keyword : candidates) {
            if (matches(text, keyword)) {
                found.add(keyword);
            }
        }
        return found;
    }

    public static boolean matches(NormalizedText text, Keyword keyword) {
        String haystack = " " + (keyword.requiresDiacritics() ? text.accented() : text.plain()) + " ";
        String needle = " " + keyword.phrase() + " ";
        int from = 0;
        while (true) {
            int index = haystack.indexOf(needle, from);
            if (index < 0) {
                return false;
            }
            if (!isNegated(haystack.substring(0, index + 1), keyword.requiresDiacritics())) {
                return true;
            }
            from = index + 1;
        }
    }

    /** Có tín hiệu nguy hiểm tính mạng không — dùng cả cho chốt an toàn khi hậu xử lý kết quả LLM. */
    public static List<Keyword> criticalSignals(NormalizedText text) {
        List<Keyword> found = new ArrayList<>(matches(text, CRITICAL_SIGNALS));
        List<Keyword> children = matches(text, CHILD_TERMS);
        if (!children.isEmpty() && matches(text, INSIDE_CAR)) {
            found.add(children.getFirst());
        }
        return found;
    }

    private static boolean isNegated(String before, boolean accentedForm) {
        String prefix = accentedForm ? TextNormalizer.plain(before) : before.trim();
        for (String negation : NEGATIONS) {
            if (prefix.equals(negation) || prefix.endsWith(" " + negation)) {
                return true;
            }
        }
        return false;
    }

    private static Keyword kw(String label, int weight) {
        return new Keyword(label, TextNormalizer.plain(label), weight, false);
    }

    private static Keyword accentedKw(String label) {
        return new Keyword(label, TextNormalizer.accented(label), 1, true);
    }
}
