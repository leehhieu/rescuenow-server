package com.example.rescueserver.request;

import java.time.Instant;

/** Đã tiếp nhận: chỉ chuyển được sang "đang xử lý" khi công ty đến hiện trường (UC-23). */
final class AcceptedState implements RequestState {

    static final AcceptedState INSTANCE = new AcceptedState();

    private AcceptedState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.ACCEPTED;
    }

    @Override
    public void start(RescueRequest request, Instant now) {
        request.moveTo(RequestStatus.IN_PROGRESS, now);
    }
}
