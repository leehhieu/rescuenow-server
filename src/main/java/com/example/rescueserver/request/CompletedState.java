package com.example.rescueserver.request;

/** Hoàn tất: trạng thái cuối — mọi hành động đều không hợp lệ (dùng cài đặt mặc định của {@link RequestState}). */
final class CompletedState implements RequestState {

    static final CompletedState INSTANCE = new CompletedState();

    private CompletedState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.COMPLETED;
    }
}
