package com.example.rescueserver.request;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RequestStatusHistoryRepository extends JpaRepository<RequestStatusHistory, Long> {

    /** Dòng thời gian của một yêu cầu, cũ nhất trước, kèm người thực hiện (để suy ra {@code actorRole}). */
    @Query("""
            select h from RequestStatusHistory h left join fetch h.actor
            where h.request.id = :requestId
            order by h.createdAt asc, h.id asc
            """)
    List<RequestStatusHistory> findTimeline(@Param("requestId") Long requestId);
}
