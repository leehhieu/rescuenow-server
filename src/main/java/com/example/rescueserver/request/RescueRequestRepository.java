package com.example.rescueserver.request;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RescueRequestRepository extends JpaRepository<RescueRequest, Long> {

    /** BR-04: người dùng đã có yêu cầu đang mở chưa. */
    boolean existsByUserIdAndStatusIn(Long userId, Collection<RequestStatus> statuses);

    Optional<RescueRequest> findFirstByUserIdAndStatusInOrderByCreatedAtDesc(Long userId,
                                                                            Collection<RequestStatus> statuses);

    /** Lịch sử của người dùng (UC-16), mới nhất trước, kèm công ty. */
    @Query("""
            select r from RescueRequest r join fetch r.company
            where r.user.id = :userId
            order by r.createdAt desc, r.id desc
            """)
    List<RescueRequest> findByUser(@Param("userId") Long userId, Pageable pageable);

    /** Chỉ chủ sở hữu thấy (khác → coi như không tồn tại, 404). */
    Optional<RescueRequest> findByIdAndUserId(Long id, Long userId);

    /** Chỉ công ty được chọn thấy. */
    Optional<RescueRequest> findByIdAndCompanyId(Long id, Long companyId);

    /** Danh sách cho công ty theo nhóm trạng thái; thứ tự từng nhóm do service quyết định. */
    @Query("""
            select r from RescueRequest r
            where r.company.id = :companyId and r.status in :statuses
            order by r.createdAt desc, r.id desc
            """)
    List<RescueRequest> findForCompany(@Param("companyId") Long companyId,
                                       @Param("statuses") Collection<RequestStatus> statuses, Pageable pageable);

    /** BR-06: id các yêu cầu còn chờ đã tạo trước mốc {@code cutoff} (chỉ số {@code (status, created_at)}). */
    @Query("select r.id from RescueRequest r where r.status = :status and r.createdAt < :cutoff order by r.createdAt")
    List<Long> findIdsByStatusCreatedBefore(@Param("status") RequestStatus status, @Param("cutoff") Instant cutoff);
}
