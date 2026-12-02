package com.example.rescueserver.review;

import java.time.Clock;
import java.util.List;

import com.example.rescueserver.admin.dto.AdminReviewDto;
import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.common.error.ApiException;
import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.request.RescueRequest;
import com.example.rescueserver.request.RescueRequestRepository;
import com.example.rescueserver.review.dto.ReviewDto;
import com.example.rescueserver.review.dto.ReviewRequest;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * UC-15 (đánh giá, BR-08) và UC-42 (admin ẩn / hiện). Mỗi lần tạo / ẩn / hiện đều tính lại {@code rating_avg},
 * {@code rating_count} của công ty <b>trong cùng transaction</b> (khử chuẩn hoá có chủ đích, chỉ tính bài không ẩn).
 */
@Service
public class ReviewService {

    static final int ADMIN_LIST_LIMIT = 100;

    private final ReviewRepository reviewRepository;
    private final RescueRequestRepository requestRepository;
    private final Clock clock;

    public ReviewService(ReviewRepository reviewRepository, RescueRequestRepository requestRepository, Clock clock) {
        this.reviewRepository = reviewRepository;
        this.requestRepository = requestRepository;
        this.clock = clock;
    }

    /** Chủ yêu cầu (khác → 404), yêu cầu {@code COMPLETED} (khác → 422), chưa đánh giá (lần 2 → 409). */
    @Transactional
    public ReviewDto create(CurrentUser user, Long requestId, ReviewRequest body) {
        RescueRequest request = requestRepository.findByIdAndUserId(requestId, user.id())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy yêu cầu cứu hộ"));
        if (request.getStatus() != RequestStatus.COMPLETED) {
            throw new ApiException(ErrorCode.REVIEW_NOT_ALLOWED);
        }
        if (reviewRepository.existsByRequestId(requestId)) {
            throw new ApiException(ErrorCode.DUPLICATE, "Bạn đã đánh giá yêu cầu này");
        }
        Review review = reviewRepository.saveAndFlush(
                new Review(request, body.rating(), body.comment(), clock.instant()));
        recalculate(request.getCompany());
        return ReviewDto.from(review);
    }

    @Transactional(readOnly = true)
    public List<AdminReviewDto> listForAdmin(Boolean hidden) {
        return reviewRepository.findForAdmin(hidden, PageRequest.of(0, ADMIN_LIST_LIMIT)).stream()
                .map(AdminReviewDto::from).toList();
    }

    @Transactional
    public AdminReviewDto hide(Long reviewId) {
        return changeVisibility(reviewId, true);
    }

    @Transactional
    public AdminReviewDto unhide(Long reviewId) {
        return changeVisibility(reviewId, false);
    }

    private AdminReviewDto changeVisibility(Long reviewId, boolean hidden) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Không tìm thấy đánh giá"));
        if (hidden) {
            review.hide();
        } else {
            review.unhide();
        }
        reviewRepository.flush();
        recalculate(review.getRequest().getCompany());
        return AdminReviewDto.from(review);
    }

    /** Tính lại điểm công ty từ các đánh giá không ẩn (gọi sau khi đã flush thay đổi của đánh giá). */
    @Transactional
    public void recalculate(Company company) {
        RatingSummary summary = reviewRepository.summarize(company.getId());
        company.updateRating(summary.averageOrZero(), summary.countAsInt());
    }
}
