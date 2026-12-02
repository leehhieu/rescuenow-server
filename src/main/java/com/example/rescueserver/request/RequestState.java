package com.example.rescueserver.request;

import java.time.Instant;

import com.example.rescueserver.company.RescueVehicle;

/**
 * State pattern cho vòng đời {@link RescueRequest}. Mỗi trạng thái là một lớp; hành động không được trạng thái đó ghi
 * đè sẽ rơi vào cài đặt mặc định ở đây và ném {@link InvalidStateTransitionException}. Bảng chuyển hợp lệ:
 * <pre>
 * PENDING     → accept → ACCEPTED · cancel → CANCELLED · expire → EXPIRED
 * ACCEPTED    → start → IN_PROGRESS
 * IN_PROGRESS → complete → COMPLETED
 * COMPLETED / CANCELLED / EXPIRED: trạng thái cuối, không có chuyển nào
 * </pre>
 * Các lớp trạng thái cùng package với entity để gọi được các hàm package-private của nó ({@code moveTo}, …).
 */
interface RequestState {

    RequestStatus status();

    default void accept(RescueRequest request, RescueVehicle vehicle, String staffName, int etaMinutes, Instant now) {
        throw new InvalidStateTransitionException("nhận yêu cầu", status());
    }

    default void start(RescueRequest request, Instant now) {
        throw new InvalidStateTransitionException("bắt đầu xử lý", status());
    }

    default void complete(RescueRequest request, long finalPrice, Instant now) {
        throw new InvalidStateTransitionException("hoàn tất", status());
    }

    default void cancel(RescueRequest request, Instant now) {
        throw new InvalidStateTransitionException("huỷ", status());
    }

    default void expire(RescueRequest request, Instant now) {
        throw new InvalidStateTransitionException("chuyển sang hết hạn", status());
    }

    /** Đối tượng trạng thái (không giữ dữ liệu nên dùng chung một thể hiện) ứng với giá trị lưu trong CSDL. */
    static RequestState of(RequestStatus status) {
        return switch (status) {
            case PENDING -> PendingState.INSTANCE;
            case ACCEPTED -> AcceptedState.INSTANCE;
            case IN_PROGRESS -> InProgressState.INSTANCE;
            case COMPLETED -> CompletedState.INSTANCE;
            case CANCELLED -> CancelledState.INSTANCE;
            case EXPIRED -> ExpiredState.INSTANCE;
        };
    }
}
