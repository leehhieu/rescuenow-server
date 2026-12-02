package com.example.rescueserver.request;

import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * BR-06: yêu cầu {@code PENDING} quá {@code app.request.pending-timeout} → {@code EXPIRED}. Mỗi yêu cầu hết hạn trong
 * <b>transaction riêng</b>: một yêu cầu vừa được công ty nhận (khoá lạc quan) chỉ làm bỏ qua yêu cầu đó, không ảnh
 * hưởng các yêu cầu khác. Thời điểm {@code now} truyền vào để test điều khiển được thời gian.
 */
@Service
public class RequestExpiryService {

    static final String EXPIRED_NOTE = "Quá thời gian chờ";

    private static final Logger log = LoggerFactory.getLogger(RequestExpiryService.class);

    private final RescueRequestRepository requestRepository;
    private final ApplicationEventPublisher events;
    private final RequestProperties properties;
    private final TransactionTemplate perRequest;

    public RequestExpiryService(RescueRequestRepository requestRepository, ApplicationEventPublisher events,
                                RequestProperties properties, PlatformTransactionManager transactionManager) {
        this.requestRepository = requestRepository;
        this.events = events;
        this.properties = properties;
        this.perRequest = new TransactionTemplate(transactionManager);
        this.perRequest.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    /** @return số yêu cầu đã chuyển sang {@code EXPIRED} */
    public int expireOverdue(Instant now) {
        Instant cutoff = now.minus(properties.pendingTimeout());
        List<Long> overdue = requestRepository.findIdsByStatusCreatedBefore(RequestStatus.PENDING, cutoff);
        int expired = 0;
        for (Long id : overdue) {
            try {
                Boolean done = perRequest.execute(tx -> expireOne(id, cutoff, now));
                if (Boolean.TRUE.equals(done)) {
                    expired++;
                }
            } catch (ObjectOptimisticLockingFailureException e) {
                log.info("Bỏ qua hết hạn yêu cầu {}: vừa được cập nhật đồng thời (công ty nhận / người dùng huỷ)", id);
            }
        }
        if (expired > 0) {
            log.info("Đã chuyển {} yêu cầu sang EXPIRED", expired);
        }
        return expired;
    }

    /** Đọc lại trong transaction riêng: trạng thái có thể đã đổi sau khi lấy danh sách id. */
    private boolean expireOne(Long id, Instant cutoff, Instant now) {
        RescueRequest request = requestRepository.findById(id).orElse(null);
        if (request == null || request.getStatus() != RequestStatus.PENDING
                || !request.getCreatedAt().isBefore(cutoff)) {
            return false;
        }
        request.expire(now);
        events.publishEvent(RequestStatusChangedEvent.of(request, RequestStatus.PENDING, null, EXPIRED_NOTE));
        requestRepository.flush();
        return true;
    }
}
