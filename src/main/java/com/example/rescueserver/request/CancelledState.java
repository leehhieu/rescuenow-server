package com.example.rescueserver.request;

/** Đã huỷ: trạng thái cuối — mọi hành động đều không hợp lệ (dùng cài đặt mặc định của {@link RequestState}). */
final class CancelledState implements RequestState {

    static final CancelledState INSTANCE = new CancelledState();

    private CancelledState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.CANCELLED;
    }
}
