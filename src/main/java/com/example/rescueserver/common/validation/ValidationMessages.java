package com.example.rescueserver.common.validation;

/**
 * Quy tắc và thông báo validate dùng chung — phải khớp bảng "dữ liệu đầu vào" trong báo cáo
 * (Plan/02-api.md mục 3). Sửa ở đây thì sửa cả bảng đó.
 */
public final class ValidationMessages {

    public static final String PHONE_REGEX = "^0\\d{9}$";
    public static final String COMPANY_PHONE_REGEX = "^0\\d{9,10}$";
    public static final String LICENSE_NO_REGEX = "^\\d{10}(-\\d{3})?$";
    /** Áp dụng sau khi đã viết hoa. */
    public static final String PLATE_NO_REGEX = "^\\d{2}[A-Z]{1,2}\\d?-\\d{3}\\.?\\d{1,2}$";

    public static final String FULL_NAME = "Họ tên phải từ 2 đến 100 ký tự";
    public static final String PHONE = "Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0";
    public static final String EMAIL = "Email không hợp lệ";
    public static final String PASSWORD = "Mật khẩu phải từ 6 đến 64 ký tự";
    public static final String PASSWORD_REQUIRED = "Vui lòng nhập mật khẩu";

    public static final String COMPANY_NAME = "Tên công ty phải từ 3 đến 150 ký tự";
    public static final String LICENSE_NO = "Mã số doanh nghiệp gồm 10 chữ số (chi nhánh thêm -xxx)";
    public static final String ADDRESS = "Địa chỉ phải từ 5 đến 255 ký tự";
    public static final String COMPANY_PHONE = "Số điện thoại công ty gồm 10–11 chữ số và bắt đầu bằng 0";
    public static final String COORDINATE = "Toạ độ phải nằm trong lãnh thổ Việt Nam";
    public static final String SERVICE_RADIUS = "Bán kính phục vụ từ 1 đến 50 km";

    public static final String SERVICE_CODE_REQUIRED = "Vui lòng chọn dịch vụ";
    public static final String VEHICLE_TYPE_REQUIRED = "Vui lòng chọn loại xe";
    public static final String BASE_PRICE = "Giá cơ bản từ 0 đến 10.000.000 đ";
    public static final String PRICE_PER_KM = "Giá theo km từ 0 đến 1.000.000 đ";

    public static final String PLATE_NO = "Biển số không đúng định dạng (vd 29C-123.45)";
    public static final String VEHICLE_KIND_REQUIRED = "Vui lòng chọn loại xe cứu hộ";
    public static final String EQUIPMENT = "Mô tả thiết bị tối đa 255 ký tự";
    public static final String VEHICLE_STATUS = "Chỉ được chọn trạng thái Sẵn sàng hoặc Bảo trì";

    public static final String DESCRIPTION = "Mô tả sự cố phải từ 10 đến 1000 ký tự";
    public static final String CATEGORY_REQUIRED = "Vui lòng chọn loại sự cố";
    public static final String URGENCY_REQUIRED = "Vui lòng chọn mức khẩn cấp";
    public static final String COMPANY_SELECT_REQUIRED = "Vui lòng chọn đơn vị cứu hộ";

    public static final String VEHICLE_SELECT_REQUIRED = "Vui lòng chọn xe cứu hộ";
    public static final String STAFF_NAME = "Tên nhân viên phải từ 2 đến 100 ký tự";
    public static final String ETA_MINUTES = "Thời gian đến dự kiến từ 1 đến 180 phút";
    public static final String FINAL_PRICE = "Giá cuối từ 0 đến 50.000.000 đ";
    public static final String NOTE = "Ghi chú tối đa 255 ký tự";

    public static final String RATING = "Điểm đánh giá từ 1 đến 5 sao";
    public static final String COMMENT = "Bình luận tối đa 500 ký tự";

    public static final String ADMIN_NOTE = "Vui lòng nhập lý do (5–255 ký tự)";

    public static final String ACCOUNT_REQUIRED = "Vui lòng nhập thông tin tài khoản";
    public static final String COMPANY_REQUIRED = "Vui lòng nhập thông tin công ty";

    public static final String CHAT_MESSAGES = "Hội thoại phải có từ 1 đến 10 tin nhắn";
    public static final String CHAT_TEXT = "Tin nhắn phải từ 1 đến 500 ký tự";
    public static final String CHAT_ROLE_REQUIRED = "Thiếu vai trò của tin nhắn";
    public static final String CHAT_LAST_MESSAGE = "Tin nhắn cuối phải là của người dùng";

    private ValidationMessages() {
    }

    public static String trim(String value) {
        return value == null ? null : value.trim();
    }

    public static String trimToNull(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }
}
