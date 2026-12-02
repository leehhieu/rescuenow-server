package com.example.rescueserver.matching;

import java.util.List;
import java.util.Optional;

/** Strategy: lọc và xếp hạng công ty cứu hộ cho một sự cố (UC-12). */
public interface MatchingStrategy {

    /** BR-03: công ty có được phép xuất hiện trong gợi ý / nhận yêu cầu cho truy vấn này không. */
    boolean isEligible(MatchCandidate candidate, MatchQuery query);

    /** Báo giá cho một công ty (khoảng cách, ETA, giá) — rỗng nếu không thoả BR-03. Dùng lại khi tạo yêu cầu. */
    Optional<MatchResult> quote(MatchCandidate candidate, MatchQuery query);

    /** Lọc BR-03 rồi xếp hạng, trả tối đa {@code limit} công ty, điểm giảm dần. */
    List<MatchResult> rank(MatchQuery query, List<MatchCandidate> candidates, int limit);
}
