package com.example.rescueserver.request;

import java.util.EnumSet;
import java.util.Set;

/** Trạng thái yêu cầu cứu hộ (Plan/01-du-lieu.md mục 2) kèm nhãn tiếng Việt dùng trong thông báo lỗi. */
public enum RequestStatus {
    PENDING("Chờ tiếp nhận"),
    ACCEPTED("Đã tiếp nhận"),
    IN_PROGRESS("Đang xử lý"),
    COMPLETED("Hoàn tất"),
    CANCELLED("Đã huỷ"),
    EXPIRED("Hết hạn chờ");

    /** Trạng thái "đang mở" của BR-04: mỗi người dùng tối đa một yêu cầu ở các trạng thái này. */
    public static final Set<RequestStatus> OPEN = EnumSet.of(PENDING, ACCEPTED, IN_PROGRESS);
    public static final Set<RequestStatus> ACTIVE = EnumSet.of(ACCEPTED, IN_PROGRESS);
    public static final Set<RequestStatus> FINISHED = EnumSet.of(COMPLETED, CANCELLED, EXPIRED);

    private final String label;

    RequestStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
