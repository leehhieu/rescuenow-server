package com.example.rescueserver.matching.dto;

import java.util.List;

import com.example.rescueserver.company.Company;
import com.example.rescueserver.matching.MatchResult;

/** Một công ty gợi ý (Plan/02-api.md mục 5.3). {@code ratingAvg} làm tròn 1 chữ số, {@code score} 2 chữ số. */
public record MatchDto(
        Long companyId,
        String companyName,
        String companyPhone,
        double distanceKm,
        int etaMinutes,
        long estimatedPrice,
        double ratingAvg,
        int ratingCount,
        double score,
        List<String> reasons) {

    public static MatchDto from(MatchResult r) {
        Company c = r.company();
        return new MatchDto(c.getId(), c.getName(), c.getPhone(), r.distanceKm(), r.etaMinutes(),
                r.estimatedPrice(), Math.round(c.getRatingAvg() * 10) / 10.0, c.getRatingCount(),
                Math.round(r.score() * 100) / 100.0, r.reasons());
    }
}
