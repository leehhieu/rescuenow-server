package com.example.rescueserver.request;

import java.time.Instant;

/** Đang xử lý: chỉ hoàn tất được (UC-24) — ghi giá cuối, trả xe về {@code AVAILABLE}. */
final class InProgressState implements RequestState {

    static final InProgressState INSTANCE = new InProgressState();

    private InProgressState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.IN_PROGRESS;
    }

    @Override
    public void complete(RescueRequest request, long finalPrice, Instant now) {
        request.recordCompletion(finalPrice, now);
        request.getVehicle().markAvailable();
        request.moveTo(RequestStatus.COMPLETED, now);
    }
}
