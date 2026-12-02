package com.example.rescueserver.auth.dto;

/**
 * Thông báo validate dùng chung — phải khớp bảng "dữ liệu đầu vào" trong báo cáo (Plan/02-api.md mục 3).
 */
public final class Messages {

    public static final String PHONE_REGEX = "^0\\d{9}$";

    public static final String FULL_NAME = "Họ tên phải từ 2 đến 100 ký tự";
    public static final String PHONE = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0";
    public static final String EMAIL = "Email không hợp lệ";
    public static final String PASSWORD = "Mật khẩu phải từ 6 đến 64 ký tự";
    public static final String PASSWORD_REQUIRED = "Vui lòng nhập mật khẩu";

    private Messages() {
    }

    static String trim(String value) {
        return value == null ? null : value.trim();
    }

    static String trimToNull(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
