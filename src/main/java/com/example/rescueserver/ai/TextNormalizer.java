package com.example.rescueserver.ai;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import com.example.rescueserver.common.domain.VehicleType;

/**
 * Chuẩn hoá mô tả sự cố tiếng Việt cho bộ luật từ khoá và khoá cache.
 *
 * <ul>
 *   <li>{@code plain}: chữ thường, bỏ dấu ({@code đ → d}), bỏ ký tự đặc biệt, gộp khoảng trắng, mở rộng viết tắt
 *       ({@code k → khong}, {@code dc → duoc}, {@code xm → xe may}…).</li>
 *   <li>{@code accented}: chữ thường <b>còn dấu</b> — để khớp những từ mà bỏ dấu sẽ nhập nhằng
 *       ("cháy"/"chạy" cùng thành {@code chay}).</li>
 * </ul>
 */
public final class TextNormalizer {

    private static final Pattern COMBINING_MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALNUM_ASCII = Pattern.compile("[^a-z0-9]+");
    private static final Pattern NON_ALNUM_UNICODE = Pattern.compile("[^\\p{L}\\p{N}]+");

    /** Viết tắt kiểu tin nhắn → từ đầy đủ (so khớp theo từng từ, sau khi đã bỏ dấu). */
    static final Map<String, String> ABBREVIATIONS = Map.ofEntries(
            Map.entry("k", "khong"), Map.entry("ko", "khong"), Map.entry("kh", "khong"),
            Map.entry("khg", "khong"), Map.entry("hk", "khong"), Map.entry("hok", "khong"),
            Map.entry("dc", "duoc"), Map.entry("dk", "duoc"),
            Map.entry("xm", "xe may"), Map.entry("oto", "o to"), Map.entry("bt", "binh thuong"),
            Map.entry("r", "roi"), Map.entry("ng", "nguoi"), Map.entry("dg", "dang"),
            Map.entry("vs", "voi"), Map.entry("cty", "cong ty"), Map.entry("j", "gi"),
            Map.entry("ae", "anh em"), Map.entry("trc", "truoc"), Map.entry("acquy", "ac quy"));

    private TextNormalizer() {
    }

    /** Hai dạng chuẩn hoá của cùng một mô tả. */
    public record NormalizedText(String plain, String accented) {

        /** Có cụm {@code phrase} (đã chuẩn hoá) đứng thành từ trọn vẹn trong dạng tương ứng không. */
        public boolean containsPhrase(String phrase, boolean accentedForm) {
            String text = accentedForm ? accented : plain;
            return indexOfPhrase(text, phrase) >= 0;
        }

        /** Vị trí (tính theo ký tự, trên dạng tương ứng) của cụm, -1 nếu không có. */
        public int indexOf(String phrase, boolean accentedForm) {
            return indexOfPhrase(accentedForm ? accented : plain, phrase);
        }

        private static int indexOfPhrase(String text, String phrase) {
            int index = (" " + text + " ").indexOf(" " + phrase + " ");
            return index;
        }
    }

    public static NormalizedText normalize(String text) {
        return new NormalizedText(plain(text), accented(text));
    }

    /** Dạng không dấu, đã mở rộng viết tắt. */
    public static String plain(String text) {
        if (text == null) {
            return "";
        }
        String lower = text.toLowerCase(Locale.ROOT).replace('đ', 'd');
        String noMarks = COMBINING_MARKS.matcher(Normalizer.normalize(lower, Normalizer.Form.NFD)).replaceAll("");
        String cleaned = NON_ALNUM_ASCII.matcher(noMarks).replaceAll(" ").trim();
        if (cleaned.isEmpty()) {
            return "";
        }
        StringBuilder out = new StringBuilder(cleaned.length() + 16);
        for (String token : cleaned.split(" ")) {
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(ABBREVIATIONS.getOrDefault(token, token));
        }
        return out.toString();
    }

    /** Dạng còn dấu (NFC), chữ thường, bỏ ký tự đặc biệt, gộp khoảng trắng. */
    public static String accented(String text) {
        if (text == null) {
            return "";
        }
        String lower = Normalizer.normalize(text, Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        return NON_ALNUM_UNICODE.matcher(lower).replaceAll(" ").trim();
    }

    /**
     * SHA-256 (hex, 64 ký tự) của "mô tả đã chuẩn hoá | loại xe" — khoá cache và cột {@code input_hash} của log
     * (không lưu nguyên văn mô tả).
     */
    public static String inputHash(String description, VehicleType vehicleType) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest((plain(description) + "|" + vehicleType).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("JVM thiếu SHA-256", e);
        }
    }
}
