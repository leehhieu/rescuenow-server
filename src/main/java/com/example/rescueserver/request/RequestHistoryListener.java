package com.example.rescueserver.request;

import com.example.rescueserver.user.UserRepository;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Observer: ghi một dòng {@code request_status_history} cho mỗi {@link RequestStatusChangedEvent}. {@code @EventListener}
 * đồng bộ nên chạy trong cùng transaction với lần chuyển trạng thái — lỗi thì cả hai cùng rollback, lịch sử không bao
 * giờ lệch với trạng thái.
 */
@Component
public class RequestHistoryListener {

    private final RescueRequestRepository requestRepository;
    private final RequestStatusHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public RequestHistoryListener(RescueRequestRepository requestRepository,
                                  RequestStatusHistoryRepository historyRepository, UserRepository userRepository) {
        this.requestRepository = requestRepository;
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    @EventListener
    public void onStatusChanged(RequestStatusChangedEvent event) {
        historyRepository.save(new RequestStatusHistory(
                requestRepository.getReferenceById(event.requestId()),
                event.from(), event.to(),
                event.actorId() == null ? null : userRepository.getReferenceById(event.actorId()),
                event.note(), event.at()));
    }
}
