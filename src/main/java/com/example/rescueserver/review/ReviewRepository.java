package com.example.rescueserver.review;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByRequestId(Long requestId);

    Optional<Review> findByRequestId(Long requestId);

    /** Điểm trung bình và số lượt của công ty, chỉ tính đánh giá không bị ẩn. */
    @Query("""
            select new com.example.rescueserver.review.RatingSummary(avg(r.rating), count(r))
            from Review r where r.request.company.id = :companyId and r.hidden = false
            """)
    RatingSummary summarize(@Param("companyId") Long companyId);

    /** Đánh giá không bị ẩn của công ty, mới nhất trước — hồ sơ công khai (UC-18). */
    @Query("""
            select r from Review r
            where r.request.company.id = :companyId and r.hidden = false
            order by r.createdAt desc, r.id desc
            """)
    List<Review> findVisibleForCompany(@Param("companyId") Long companyId, Pageable pageable);

    /** Danh sách cho admin (UC-42), lọc theo ẩn/hiện (tuỳ chọn), mới nhất trước. */
    @Query("""
            select r from Review r join fetch r.request q join fetch q.company join fetch q.user
            where (:hidden is null or r.hidden = :hidden)
            order by r.createdAt desc, r.id desc
            """)
    List<Review> findForAdmin(@Param("hidden") Boolean hidden, Pageable pageable);
}
