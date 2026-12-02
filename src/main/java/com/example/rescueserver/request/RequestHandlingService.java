package com.example.rescueserver.request;

import java.time.Clock;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyAccess;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.company.RescueVehicleRepository;
import com.example.rescueserver.request.dto.AcceptRequest;
import com.example.rescueserver.request.dto.CompanyRequestDetailDto;
import com.example.rescueserver.request.dto.CompanyRequestSummaryDto;
import com.example.rescueserver.request.dto.CompleteRequest;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Phía công ty của quy trình 4.2: xem yêu cầu (UC-21), nhận + điều xe + nhân viên + ETA (UC-22), bắt đầu (UC-23),
 * hoàn tất + ghi giá cuối (UC-24). Quyền theo trạng thái công ty (Plan/02-api.md mục 4): công ty tạm khoá vẫn xem và
 * làm nốt việc đã nhận, nhưng không nhận việc mới.
 */
@Service
public class RequestHandlingService {

    static final Set<CompanyStatus> CAN_VIEW = EnumSet.of(CompanyStatus.APPROVED, CompanyStatus.SUSPENDED);
    static final Set<CompanyStatus> CAN_ACCEPT = EnumSet.of(CompanyStatus.APPROVED);
    static final Set<CompanyStatus> CAN_WORK = EnumSet.of(CompanyStatus.APPROVED, CompanyStatus.SUSPENDED);
    static final int DONE_LIMIT = 50;

    /** Chờ nhận: khẩn cấp lên đầu, cùng mức thì chờ lâu nhất trước. */
    private static final Comparator<RescueRequest> PENDING_ORDER =
            Comparator.comparing(RescueRequest::getUrgency).reversed()
                    .thenComparing(RescueRequest::getCreatedAt)
                    .thenComparing(RescueRequest::getId);
    /** Đang làm: việc nhận sớm nhất trước. */
    private static final Comparator<RescueRequest> ACTIVE_ORDER =
            Comparator.comparing(RescueRequest::getCreatedAt).thenComparing(RescueRequest::getId);

    private final CompanyAccess companyAccess;
    private final RescueRequestRepository requestRepository;
    private final RescueVehicleRepository vehicleRepository;
    private final RequestDetailMapper mapper;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public RequestHandlingService(CompanyAccess companyAccess, RescueRequestRepository requestRepository,
                                  RescueVehicleRepository vehicleRepository, RequestDetailMapper mapper,
                                  ApplicationEventPublisher events, Clock clock) {
        this.companyAccess = companyAccess;
        this.requestRepository = requestRepository;
        this.vehicleRepository = vehicleRepository;
        this.mapper = mapper;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<CompanyRequestSummaryDto> list(CurrentUser user, RequestGroup group) {
        Company company = companyAccess.currentCompany(user, CAN_VIEW);
        List<RescueRequest> requests = switch (group) {
            case PENDING -> sorted(requestRepository.findForCompany(company.getId(),
                    EnumSet.of(RequestStatus.PENDING), Pageable.unpaged()), PENDING_ORDER);
            case ACTIVE -> sorted(requestRepository.findForCompany(company.getId(), RequestStatus.ACTIVE,
                    Pageable.unpaged()), ACTIVE_ORDER);
            case DONE -> requestRepository.findForCompany(company.getId(), RequestStatus.FINISHED,
                    PageRequest.of(0, DONE_LIMIT));
        };
        return requests.stream().map(CompanyRequestSummaryDto::from).toList();
    }

    @Transactional(readOnly = true)
    public CompanyRequestDetailDto get(CurrentUser user, Long id) {
        Company company = companyAccess.currentCompany(user, CAN_VIEW);
        return mapper.toCompanyDetail(findOwn(company, id));
    }

    /**
     * BR-07: chỉ công ty được chọn (khác → 404), xe phải của công ty mình (khác → 422) và đang {@code AVAILABLE}
     * (lớp trạng thái chuyển xe sang {@code BUSY}, không sẵn sàng → 422). {@code etaMinutes} bỏ trống → giữ ETA gợi ý.
     */
    @Transactional
    public CompanyRequestDetailDto accept(CurrentUser user, Long id, AcceptRequest body) {
        Company company = companyAccess.currentCompany(user, CAN_ACCEPT);
        RescueRequest request = findOwn(company, id);
        RescueVehicle vehicle = vehicleRepository.findByIdAndCompanyId(body.vehicleId(), company.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.VEHICLE_NOT_AVAILABLE));
        int eta = body.etaMinutes() != null ? body.etaMinutes() : request.getEtaMinutes();
        return transition(user, request, null, r -> r.accept(vehicle, body.staffName(), eta, clock.instant()));
    }

    @Transactional
    public CompanyRequestDetailDto start(CurrentUser user, Long id) {
        Company company = companyAccess.currentCompany(user, CAN_WORK);
        return transition(user, findOwn(company, id), null, r -> r.start(clock.instant()));
    }

    @Transactional
    public CompanyRequestDetailDto complete(CurrentUser user, Long id, CompleteRequest body) {
        Company company = companyAccess.currentCompany(user, CAN_WORK);
        return transition(user, findOwn(company, id), body.note(),
                r -> r.complete(body.finalPrice(), clock.instant()));
    }

    /** Chuyển trạng thái → phát sự kiện ghi lịch sử → flush để xung đột khoá lạc quan thành 409 ngay tại đây. */
    private CompanyRequestDetailDto transition(CurrentUser user, RescueRequest request, String note,
                                               Consumer<RescueRequest> action) {
        RequestStatus from = request.getStatus();
        action.accept(request);
        events.publishEvent(RequestStatusChangedEvent.of(request, from, user.id(), note));
        requestRepository.flush();
        return mapper.toCompanyDetail(request);
    }

    private RescueRequest findOwn(Company company, Long id) {
        return requestRepository.findByIdAndCompanyId(id, company.getId())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, RescueRequestService.NOT_FOUND_MESSAGE));
    }

    private static List<RescueRequest> sorted(List<RescueRequest> requests, Comparator<RescueRequest> order) {
        return requests.stream().sorted(order).toList();
    }
}
