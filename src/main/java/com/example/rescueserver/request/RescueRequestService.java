package com.example.rescueserver.request;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.ai.AiClassificationLogRepository;
import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.matching.MatchQuery;
import com.example.rescueserver.matching.MatchResult;
import com.example.rescueserver.matching.MatchingService;
import com.example.rescueserver.request.dto.CreateRescueRequest;
import com.example.rescueserver.request.dto.RequestDetailDto;
import com.example.rescueserver.request.dto.RequestSummaryDto;
import com.example.rescueserver.user.UserRepository;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phía người dùng của quy trình 4.1: tạo (UC-10), theo dõi (UC-13), huỷ (UC-14), xem lịch sử (UC-16). Mọi lần đổi
 * trạng thái phát {@link RequestStatusChangedEvent} để ghi lịch sử.
 */
@Service
public class RescueRequestService {

    static final int HISTORY_LIMIT = 50;
    static final String NOT_FOUND_MESSAGE = "Không tìm thấy yêu cầu cứu hộ";

    private final RescueRequestRepository requestRepository;
    private final AiClassificationLogRepository classificationRepository;
    private final UserRepository userRepository;
    private final MatchingService matchingService;
    private final RequestDetailMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public RescueRequestService(RescueRequestRepository requestRepository,
                                AiClassificationLogRepository classificationRepository, UserRepository userRepository,
                                MatchingService matchingService, RequestDetailMapper mapper,
                                ApplicationEventPublisher events, Clock clock) {
        this.requestRepository = requestRepository;
        this.classificationRepository = classificationRepository;
        this.userRepository = userRepository;
        this.matchingService = matchingService;
        this.mapper = mapper;
        this.events = events;
        this.clock = clock;
    }

    /**
     * Thứ tự kiểm: phân loại (nếu có) thuộc người dùng (422) → BR-04 (422) → công ty còn thoả BR-03 (422). Khoảng cách, giá,
     * ETA do server tự tính lại bằng đúng hàm của bước tìm kiếm — không nhận từ client.
     */
    @Transactional
    public RequestDetailDto create(CurrentUser user, CreateRescueRequest body) {
        AiClassificationLog classification = ownClassification(user, body.classificationId());
        if (requestRepository.existsByUserIdAndStatusIn(user.id(), RequestStatus.OPEN)) {
            throw new ApiException(ErrorCode.OPEN_REQUEST_EXISTS);
        }
        MatchQuery query = new MatchQuery(body.serviceCode(), body.vehicleType(), body.lat(), body.lng());
        MatchResult quote = matchingService.quote(body.companyId(), query)
                .orElseThrow(() -> new ApiException(ErrorCode.COMPANY_NOT_ELIGIBLE));

        RescueRequest request = requestRepository.save(new RescueRequest(
                userRepository.getReferenceById(user.id()), quote.company(), classification, body.toIncident(),
                new RescueRequest.Quote(quote.distanceKm(), quote.estimatedPrice(), quote.etaMinutes()),
                clock.instant()));
        events.publishEvent(RequestStatusChangedEvent.of(request, null, user.id(), null));
        return mapper.toUserDetail(request);
    }

    @Transactional(readOnly = true)
    public List<RequestSummaryDto> listMine(CurrentUser user) {
        return requestRepository.findByUser(user.id(), PageRequest.of(0, HISTORY_LIMIT)).stream()
                .map(RequestSummaryDto::from).toList();
    }

    /** Yêu cầu đang mở (BR-04 bảo đảm tối đa một) cho trang chủ; rỗng → controller trả 204. */
    @Transactional(readOnly = true)
    public Optional<RequestDetailDto> active(CurrentUser user) {
        return requestRepository.findFirstByUserIdAndStatusInOrderByCreatedAtDesc(user.id(), RequestStatus.OPEN)
                .map(mapper::toUserDetail);
    }

    @Transactional(readOnly = true)
    public RequestDetailDto get(CurrentUser user, Long id) {
        return mapper.toUserDetail(findOwn(user, id));
    }

    /** BR-05: chỉ huỷ được khi còn {@code PENDING} — luật nằm ở lớp trạng thái, sai thì 409. */
    @Transactional
    public RequestDetailDto cancel(CurrentUser user, Long id, String reason) {
        RescueRequest request = findOwn(user, id);
        RequestStatus from = request.getStatus();
        Instant now = clock.instant();
        request.cancel(now);
        events.publishEvent(RequestStatusChangedEvent.of(request, from, user.id(), reason));
        // Flush ngay để xung đột khoá lạc quan (công ty vừa nhận) thành 409 trước khi dựng kết quả
        requestRepository.flush();
        return mapper.toUserDetail(request);
    }

    /**
     * {@code classificationId} không bắt buộc (ADR-020): yêu cầu tạo từ danh sách công ty hoặc form tự điền không qua
     * AI. Có thì phải là kết quả phân loại của chính người dùng, nếu không → 422.
     */
    private AiClassificationLog ownClassification(CurrentUser user, Long classificationId) {
        if (classificationId == null) {
            return null;
        }
        return classificationRepository.findById(classificationId)
                .filter(log -> log.getUser().getId().equals(user.id()))
                .orElseThrow(() -> new ApiException(ErrorCode.CLASSIFICATION_INVALID));
    }

    private RescueRequest findOwn(CurrentUser user, Long id) {
        return requestRepository.findByIdAndUserId(id, user.id())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, NOT_FOUND_MESSAGE));
    }
}
