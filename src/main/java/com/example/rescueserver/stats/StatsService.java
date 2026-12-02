package com.example.rescueserver.stats;

import java.util.Map;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.Company;
import com.example.rescueserver.company.CompanyAccess;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.review.dto.ReviewDto;
import com.example.rescueserver.stats.dto.AdminStatsDto;
import com.example.rescueserver.stats.dto.CompanyStatsDto;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thống kê công ty (UC-33) và toàn hệ thống (UC-43). Định nghĩa chỉ số (Plan/02-api.md cuối mục 5.5):
 * <ul>
 *   <li>{@code acceptanceRate} = đã từng được nhận / (đã từng được nhận + EXPIRED) — yêu cầu CANCELLED không tính,
 *       vì người dùng tự huỷ không phản ánh việc công ty có nhận hay không;</li>
 *   <li>{@code expiredRate} = EXPIRED / (đã từng được nhận + EXPIRED);</li>
 *   <li>{@code avgResponseMinutes} = trung bình {@code accepted_at − created_at} của các yêu cầu đã được nhận;</li>
 *   <li>{@code revenue} = tổng giá cuối của yêu cầu COMPLETED; điểm đánh giá chỉ tính bài không ẩn.</li>
 * </ul>
 */
@Service
public class StatsService {

    static final int RECENT_REVIEWS = 5;

    private final StatsQueries queries;
    private final CompanyAccess companyAccess;

    public StatsService(StatsQueries queries, CompanyAccess companyAccess) {
        this.queries = queries;
        this.companyAccess = companyAccess;
    }

    /** Mọi trạng thái công ty đều xem được thống kê của mình (Plan/02-api.md mục 4). */
    @Transactional(readOnly = true)
    public CompanyStatsDto companyStats(CurrentUser user) {
        Company company = companyAccess.currentCompany(user);
        Long id = company.getId();
        Map<RequestStatus, Long> byStatus = queries.requestsByStatus(id);
        long accepted = queries.acceptedCount(id);
        long expired = byStatus.get(RequestStatus.EXPIRED);
        StatsQueries.RatingStats ratings = queries.visibleRatings(id);
        return new CompanyStatsDto(
                byStatus.values().stream().mapToLong(Long::longValue).sum(),
                byStatus,
                StatsMath.ratio(accepted, accepted + expired),
                StatsMath.averageMinutes(queries.responseTimes(id)),
                queries.revenue(id),
                StatsMath.average(ratings.average(), 1),
                ratings.count(),
                queries.recentVisibleReviews(id, RECENT_REVIEWS).stream().map(ReviewDto::from).toList());
    }

    @Transactional(readOnly = true)
    public AdminStatsDto adminStats() {
        Map<RequestStatus, Long> byStatus = queries.requestsByStatus(null);
        long accepted = queries.acceptedCount(null);
        long expired = byStatus.get(RequestStatus.EXPIRED);
        StatsQueries.RatingStats ratings = queries.visibleRatings(null);
        return new AdminStatsDto(
                byStatus,
                queries.requestsByService(),
                StatsMath.ratio(accepted, accepted + expired),
                StatsMath.ratio(expired, accepted + expired),
                StatsMath.averageMinutes(queries.responseTimes(null)),
                StatsMath.average(ratings.average(), 1),
                ratings.count(),
                queries.usersByRole(),
                queries.companiesByStatus());
    }
}
