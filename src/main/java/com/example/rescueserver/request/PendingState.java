package com.example.rescueserver.request;

import java.time.Instant;

import com.example.rescueserver.company.RescueVehicle;

/** Chờ tiếp nhận: công ty nhận (BR-07), người dùng huỷ (BR-05) hoặc job chuyển hết hạn (BR-06). */
final class PendingState implements RequestState {

    static final PendingState INSTANCE = new PendingState();

    private PendingState() {
    }

    @Override
    public RequestStatus status() {
        return RequestStatus.PENDING;
    }

    /** Xe chuyển {@code BUSY} trước (ném 422 nếu xe không còn sẵn sàng) rồi mới ghi phân công. */
    @Override
    public void accept(RescueRequest request, RescueVehicle vehicle, String staffName, int etaMinutes, Instant now) {
        vehicle.markBusy();
        request.assign(vehicle, staffName, etaMinutes, now);
        request.moveTo(RequestStatus.ACCEPTED, now);
    }

    @Override
    public void cancel(RescueRequest request, Instant now) {
        request.moveTo(RequestStatus.CANCELLED, now);
    }

    @Override
    public void expire(RescueRequest request, Instant now) {
        request.moveTo(RequestStatus.EXPIRED, now);
    }
}
