package com.example.rescueserver.assistant;

import java.util.regex.Pattern;

/**
 * Che dữ liệu cá nhân trước khi gửi tin nhắn cho LLM (NFR-08): số điện thoại Việt Nam và biển số xe. Cũng dùng để
 * xoá số điện thoại khỏi lời đáp của LLM — thẻ công ty luôn lấy từ CSDL, LLM không được tự viết SĐT (chống bịa).
 * Số khẩn cấp 3 chữ số (112–115) không bị ảnh hưởng.
 */
public final class PiiMasker {

    static final String PHONE_MASK = "[SĐT]";
    static final String PLATE_MASK = "[BIỂN SỐ]";
    static final String HIDDEN = "[đã ẩn]";

    /** 0xxxxxxxxx / +84xxxxxxxxx, cho phép dấu cách, chấm, gạch giữa các chữ số. */
    private static final Pattern PHONE = Pattern.compile("(?<![\\d+])(?:\\+84|84|0)(?:[ .-]?\\d){8,10}(?!\\d)");
    /** Biển số kiểu 29A-123.45, 30E12345, 29C1-234.56. */
    private static final Pattern PLATE = Pattern.compile(
            "(?<![\\p{L}\\d])\\d{2}\\s?[A-Za-z]{1,2}\\d?\\s?[- .]?\\s?\\d{3}[.]?\\d{1,2}(?![\\p{L}\\d])");

    private PiiMasker() {
    }

    public static String mask(String text) {
        if (text == null) {
            return "";
        }
        String noPhone = PHONE.matcher(text).replaceAll(PHONE_MASK);
        return PLATE.matcher(noPhone).replaceAll(PLATE_MASK);
    }

    /** Xoá chuỗi giống SĐT trong lời đáp của LLM. */
    public static String stripPhones(String text) {
        return text == null ? "" : PHONE.matcher(text).replaceAll(HIDDEN);
    }
}
