package com.example.rescueserver.request;

import java.time.Instant;

/**
 * Observer: phát sau mỗi lần yêu cầu đổi trạng thái (kể cả lúc tạo, {@code from = null}).
 *
 * @param actorId tài khoản thực hiện; {@code null} = hệ thống (job hết hạn)
 */
public record RequestStatusChangedEvent(Long requestId, RequestStatus from, RequestStatus to, Long actorId,
                                        String note, Instant at) {

    /** Sự kiện cho trạng thái <b>hiện tại</b> của yêu cầu, thời điểm = {@code updatedAt} do lớp trạng thái đặt. */
    public static RequestStatusChangedEvent of(RescueRequest request, RequestStatus from, Long actorId, String note) {
        return new RequestStatusChangedEvent(request.getId(), from, request.getStatus(), actorId, note,
                request.getUpdatedAt());
    }
}
