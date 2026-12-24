package com.example.rescueserver.common.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi API (Plan/02-api.md mục 2). Thông báo mặc định là tiếng Việt, hiển thị thẳng cho người dùng được;
 * nơi ném lỗi có thể truyền thông báo cụ thể hơn.
 */
public enum ErrorCode {
    VALIDATION_ERROR(400, "Dữ liệu không hợp lệ"),
    MALFORMED_REQUEST(400, "Yêu cầu không đúng định dạng"),
    UNAUTHORIZED(401, "Phiên đăng nhập không hợp lệ hoặc đã hết hạn, vui lòng đăng nhập lại"),
    BAD_CREDENTIALS(401, "Số điện thoại hoặc mật khẩu không đúng"),
    FORBIDDEN(403, "Bạn không có quyền thực hiện thao tác này"),
    ACCOUNT_LOCKED(403, "Tài khoản đã bị khoá, vui lòng liên hệ quản trị viên"),
    COMPANY_NOT_APPROVED(403, "Công ty chưa được duyệt hoặc đang bị tạm khoá"),
    NOT_FOUND(404, "Không tìm thấy dữ liệu"),
    DUPLICATE(409, "Dữ liệu đã tồn tại"),
    INVALID_STATE_TRANSITION(409, "Không thể thực hiện thao tác ở trạng thái hiện tại"),
    CONCURRENT_UPDATE(409, "Dữ liệu vừa được cập nhật, vui lòng tải lại"),
    RESOURCE_IN_USE(409, "Dữ liệu đang được sử dụng, không thể thực hiện thao tác"),
    OPEN_REQUEST_EXISTS(422, "Bạn đang có một yêu cầu cứu hộ chưa kết thúc"),
    COMPANY_NOT_ELIGIBLE(422, "Đơn vị này hiện không thể phục vụ, vui lòng chọn đơn vị khác"),
    VEHICLE_NOT_AVAILABLE(422, "Xe đã chọn không sẵn sàng"),
    REVIEW_NOT_ALLOWED(422, "Chỉ đánh giá được sau khi dịch vụ hoàn tất"),
    CLASSIFICATION_INVALID(422, "Gợi ý của trợ lý AI không còn hợp lệ, vui lòng kiểm tra lại thông tin"),
    INTERNAL_ERROR(500, "Đã có lỗi xảy ra, vui lòng thử lại sau");

    private final int status;
    private final String defaultMessage;

    ErrorCode(int status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus httpStatus() {
        return HttpStatus.valueOf(status);
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
