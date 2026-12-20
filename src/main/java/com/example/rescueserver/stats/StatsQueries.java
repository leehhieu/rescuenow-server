package com.example.rescueserver.stats;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.example.rescueserver.ai.AiChannel;
import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.request.RequestStatus;
import com.example.rescueserver.review.Review;
import com.example.rescueserver.user.Role;

import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;

import org.springframework.stereotype.Repository;

/**
 * Truy vấn đọc cho thống kê (JPQL, chạy được trên MySQL và H2). Đếm bằng {@code GROUP BY}; dữ liệu cần tính hiệu thời
 * gian hay phân vị thì lấy danh sách giá trị về để {@link StatsMath} tính. Gom ở đây để các repository nghiệp vụ không
 * phình ra vì truy vấn báo cáo. {@code companyId = null} = toàn hệ thống.
 */
@Repository
public class StatsQueries {

    private final EntityManager em;

    public StatsQueries(EntityManager em) {
        this.em = em;
    }

    // ---- Yêu cầu cứu hộ ----

    /** Số yêu cầu theo trạng thái — đủ 6 khoá, trạng thái không có yêu cầu nào = 0. */
    public Map<RequestStatus, Long> requestsByStatus(Long companyId) {
        Map<RequestStatus, Long> counts = zeros(RequestStatus.class);
        em.createQuery("""
                        select r.status, count(r) from RescueRequest r
                        where (:companyId is null or r.company.id = :companyId)
                        group by r.status
                        """, Object[].class)
                .setParameter("companyId", companyId)
                .getResultList()
                .forEach(row -> counts.put((RequestStatus) row[0], (Long) row[1]));
        return counts;
    }

    /** Tần suất dịch vụ — đủ 8 khoá. */
    public Map<ServiceCode, Long> requestsByService() {
        Map<ServiceCode, Long> counts = zeros(ServiceCode.class);
        em.createQuery("select r.serviceCode, count(r) from RescueRequest r group by r.serviceCode", Object[].class)
                .getResultList()
                .forEach(row -> counts.put((ServiceCode) row[0], (Long) row[1]));
        return counts;
    }

    /** Số yêu cầu đã từng được nhận ({@code accepted_at} có giá trị, bất kể trạng thái hiện tại). */
    public long acceptedCount(Long companyId) {
        return em.createQuery("""
                        select count(r) from RescueRequest r
                        where r.acceptedAt is not null and (:companyId is null or r.company.id = :companyId)
                        """, Long.class)
                .setParameter("companyId", companyId)
                .getSingleResult();
    }

    /** Thời gian phản hồi ({@code accepted_at − created_at}) của các yêu cầu đã được nhận. */
    public List<Duration> responseTimes(Long companyId) {
        return em.createQuery("""
                        select r.createdAt, r.acceptedAt from RescueRequest r
                        where r.acceptedAt is not null and (:companyId is null or r.company.id = :companyId)
                        """, Object[].class)
                .setParameter("companyId", companyId)
                .getResultList().stream()
                .map(row -> Duration.between((Instant) row[0], (Instant) row[1]))
                .toList();
    }

    /** Doanh thu = tổng giá cuối của các yêu cầu {@code COMPLETED}. */
    public long revenue(Long companyId) {
        Long sum = em.createQuery("""
                        select sum(r.finalPrice) from RescueRequest r
                        where r.status = :completed and (:companyId is null or r.company.id = :companyId)
                        """, Long.class)
                .setParameter("completed", RequestStatus.COMPLETED)
                .setParameter("companyId", companyId)
                .getSingleResult();
        return sum == null ? 0 : sum;
    }

    /** Yêu cầu có tham chiếu kết quả phân loại (yêu cầu seed lịch sử không có). */
    public long requestsWithAi() {
        return em.createQuery("select count(r) from RescueRequest r where r.classification is not null", Long.class)
                .getSingleResult();
    }

    /** Yêu cầu mà người dùng chọn loại sự cố <b>khác</b> gợi ý của AI (human-in-the-loop có sửa). */
    public long correctedRequests() {
        return em.createQuery("""
                        select count(r) from RescueRequest r join r.classification c
                        where r.category <> c.category
                        """, Long.class)
                .getSingleResult();
    }

    // ---- Đánh giá (chỉ bài không ẩn) ----

    public record RatingStats(Double average, long count) {
    }

    public RatingStats visibleRatings(Long companyId) {
        Object[] row = em.createQuery("""
                        select avg(rv.rating), count(rv) from Review rv
                        where rv.hidden = false and (:companyId is null or rv.request.company.id = :companyId)
                        """, Object[].class)
                .setParameter("companyId", companyId)
                .getSingleResult();
        return new RatingStats((Double) row[0], (Long) row[1]);
    }

    public List<Review> recentVisibleReviews(Long companyId, int limit) {
        TypedQuery<Review> query = em.createQuery("""
                select rv from Review rv
                where rv.hidden = false and rv.request.company.id = :companyId
                order by rv.createdAt desc, rv.id desc
                """, Review.class);
        return query.setParameter("companyId", companyId).setMaxResults(limit).getResultList();
    }

    // ---- Tài khoản, công ty ----

    public Map<Role, Long> usersByRole() {
        Map<Role, Long> counts = zeros(Role.class);
        em.createQuery("select u.role, count(u) from User u group by u.role", Object[].class)
                .getResultList()
                .forEach(row -> counts.put((Role) row[0], (Long) row[1]));
        return counts;
    }

    public Map<CompanyStatus, Long> companiesByStatus() {
        Map<CompanyStatus, Long> counts = zeros(CompanyStatus.class);
        em.createQuery("select c.status, count(c) from Company c group by c.status", Object[].class)
                .getResultList()
                .forEach(row -> counts.put((CompanyStatus) row[0], (Long) row[1]));
        return counts;
    }

    // ---- Nhật ký phân loại AI ----

    public long classificationCount() {
        return em.createQuery("select count(l) from AiClassificationLog l", Long.class).getSingleResult();
    }

    public Map<AiSource, Long> classificationsBySource() {
        Map<AiSource, Long> counts = zeros(AiSource.class);
        em.createQuery("select l.source, count(l) from AiClassificationLog l group by l.source", Object[].class)
                .getResultList()
                .forEach(row -> counts.put((AiSource) row[0], (Long) row[1]));
        return counts;
    }

    /** Chỉ các lý do đã xảy ra (map rỗng khi chưa có fallback). */
    public Map<FallbackReason, Long> fallbackReasons() {
        Map<FallbackReason, Long> counts = new EnumMap<>(FallbackReason.class);
        em.createQuery("""
                        select l.fallbackReason, count(l) from AiClassificationLog l
                        where l.fallbackReason is not null group by l.fallbackReason
                        """, Object[].class)
                .getResultList()
                .forEach(row -> counts.put((FallbackReason) row[0], (Long) row[1]));
        return counts;
    }

    public List<Integer> latenciesMs() {
        return em.createQuery("select l.latencyMs from AiClassificationLog l", Integer.class).getResultList();
    }

    public long lowConfidenceCount(double threshold) {
        return em.createQuery("select count(l) from AiClassificationLog l where l.confidence < :threshold", Long.class)
                .setParameter("threshold", threshold)
                .getSingleResult();
    }

    /** Số lượt chat với trợ lý AI (UC-17) — mỗi lượt một dòng log {@code channel = CHAT}. */
    public long chatTurns() {
        return em.createQuery("select count(l) from AiClassificationLog l where l.channel = :chat", Long.class)
                .setParameter("chat", AiChannel.CHAT)
                .getSingleResult();
    }

    /** Yêu cầu tạo từ thẻ công ty của trợ lý (tham chiếu một lượt chat). */
    public long requestsFromChat() {
        return em.createQuery("""
                        select count(r) from RescueRequest r join r.classification c where c.channel = :chat
                        """, Long.class)
                .setParameter("chat", AiChannel.CHAT)
                .getSingleResult();
    }

    /** Dịch vụ người dùng gửi + payload kết quả AI (chứa dịch vụ AI gợi ý) của mọi yêu cầu có phân loại. */
    public List<Object[]> chosenServiceAndAiResult() {
        return em.createQuery("""
                        select r.serviceCode, c.resultJson from RescueRequest r join r.classification c
                        """, Object[].class)
                .getResultList();
    }

    private static <E extends Enum<E>> Map<E, Long> zeros(Class<E> type) {
        Map<E, Long> map = new EnumMap<>(type);
        for (E value : type.getEnumConstants()) {
            map.put(value, 0L);
        }
        return map;
    }
}
