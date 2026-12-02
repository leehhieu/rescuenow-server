package com.example.rescueserver.matching;

import java.util.List;

import com.example.rescueserver.company.Company;

/**
 * Một công ty đủ điều kiện kèm báo giá: khoảng cách (km, đã làm tròn 1 chữ số — giá và ETA tính từ đúng số này nên
 * người dùng tự kiểm được), ETA, giá dự kiến; {@code score} và {@code reasons} chỉ có khi xếp hạng.
 */
public record MatchResult(Company company, double distanceKm, int etaMinutes, long estimatedPrice, double score,
                          List<String> reasons) {

    public MatchResult {
        reasons = List.copyOf(reasons);
    }

    MatchResult withRanking(double newScore, List<String> newReasons) {
        return new MatchResult(company, distanceKm, etaMinutes, estimatedPrice, newScore, newReasons);
    }
}
