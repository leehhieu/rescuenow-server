package com.example.rescueserver.request;

/** Hết hạn chờ: trạng thái cuối — mọi hành động đều không hợp lệ (dùng cài đặt mặc định của {@link RequestState}). */
final class ExpiredState implements RequestState {

    static final ExpiredState INSTANCE = new ExpiredState();

    private ExpiredState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.EXPIRED;
    }
}
