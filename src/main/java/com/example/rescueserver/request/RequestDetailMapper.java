package com.example.rescueserver.request;

import java.util.List;

import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.RescueVehicle;
import com.example.rescueserver.request.dto.CompanyRequestDetailDto;
import com.example.rescueserver.request.dto.RequestDetailDto;
import com.example.rescueserver.request.dto.RequestParts;
import com.example.rescueserver.review.ReviewRepository;
import com.example.rescueserver.review.dto.ReviewDto;
import com.example.rescueserver.user.User;

import org.springframework.stereotype.Component;

/**
 * Dựng chi tiết yêu cầu cho người dùng và cho công ty từ entity + lịch sử trạng thái. Phải gọi trong transaction
 * (các quan hệ là LAZY, {@code open-in-view=false}).
 */
@Component
public class RequestDetailMapper {

    static final String SYSTEM_ACTOR = "SYSTEM";

    private final RequestStatusHistoryRepository historyRepository;
    private final ReviewRepository reviewRepository;

    public RequestDetailMapper(RequestStatusHistoryRepository historyRepository, ReviewRepository reviewRepository) {
        this.historyRepository = historyRepository;
        this.reviewRepository = reviewRepository;
    }

    public RequestDetailDto toUserDetail(RescueRequest r) {
        ReviewDto review = review(r);
        Company c = r.getCompany();
        return new RequestDetailDto(r.getId(), r.getStatus(), r.getCreatedAt(), r.getUpdatedAt(),
                r.getVehicleType(), r.getDescription(), r.getAddressText(), r.getLat(), r.getLng(),
                r.getCategory(), r.getUrgency(), r.getServiceCode(),
                ai(r),
                new RequestParts.CompanyInfo(c.getId(), c.getName(), c.getPhone(), c.getAddress()),
                assignment(r),
                r.getDistanceKm(), r.getEtaMinutes(), r.getExpectedArrivalAt(),
                r.getEstimatedPrice(), r.getFinalPrice(),
                timeline(r), review, canCancel(r), canReview(r, review));
    }

    public CompanyRequestDetailDto toCompanyDetail(RescueRequest r) {
        ReviewDto review = review(r);
        return new CompanyRequestDetailDto(r.getId(), r.getStatus(), r.getCreatedAt(), r.getUpdatedAt(),
                r.getVehicleType(), r.getDescription(), r.getAddressText(), r.getLat(), r.getLng(),
                r.getCategory(), r.getUrgency(), r.getServiceCode(),
                ai(r), customer(r), assignment(r),
                r.getDistanceKm(), r.getEtaMinutes(), r.getExpectedArrivalAt(),
                r.getEstimatedPrice(), r.getFinalPrice(),
                timeline(r), review, canCancel(r), canReview(r, review));
    }

    private static RequestParts.Ai ai(RescueRequest r) {
        AiClassificationLog log = r.getClassification();
        return log == null ? null
                : new RequestParts.Ai(log.getCategory(), log.getUrgency(), log.getConfidence(), log.getSource());
    }

    private static RequestParts.Assignment assignment(RescueRequest r) {
        RescueVehicle v = r.getVehicle();
        return v == null ? null
                : new RequestParts.Assignment(v.getPlateNo(), v.getVehicleKind(), r.getStaffName(), r.getAcceptedAt());
    }

    /**
     * Họ tên, SĐT người dùng chỉ lộ cho công ty <b>sau khi công ty đã nhận</b>: yêu cầu còn chờ, hoặc huỷ / hết hạn
     * trước khi được nhận, đều trả {@code null}.
     */
    private static RequestParts.Customer customer(RescueRequest r) {
        if (r.getAcceptedAt() == null) {
            return null;
        }
        User u = r.getUser();
        return new RequestParts.Customer(u.getFullName(), u.getPhone());
    }

    private List<RequestParts.TimelineEntry> timeline(RescueRequest r) {
        return historyRepository.findTimeline(r.getId()).stream()
                .map(h -> new RequestParts.TimelineEntry(h.getFromStatus(), h.getToStatus(), h.getCreatedAt(),
                        h.getActor() == null ? SYSTEM_ACTOR : h.getActor().getRole().name(), h.getNote()))
                .toList();
    }

    private ReviewDto review(RescueRequest r) {
        return r.getStatus() != RequestStatus.COMPLETED ? null
                : reviewRepository.findByRequestId(r.getId()).map(ReviewDto::from).orElse(null);
    }

    private static boolean canCancel(RescueRequest r) {
        return r.getStatus() == RequestStatus.PENDING;
    }

    private static boolean canReview(RescueRequest r, ReviewDto review) {
        return r.getStatus() == RequestStatus.COMPLETED && review == null;
    }
}
