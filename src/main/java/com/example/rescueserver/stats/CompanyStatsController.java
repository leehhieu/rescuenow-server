package com.example.rescueserver.stats;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.stats.dto.CompanyStatsDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Công ty — thống kê")
public class CompanyStatsController {

    private final StatsService statsService;

    public CompanyStatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/api/company/stats")
    @Operation(summary = "Thống kê của công ty (UC-33): số yêu cầu theo trạng thái, tỉ lệ nhận, thời gian phản hồi "
            + "trung bình, doanh thu, điểm đánh giá, 5 đánh giá gần nhất")
    public CompanyStatsDto stats(@AuthenticationPrincipal Jwt jwt) {
        return statsService.companyStats(CurrentUser.from(jwt));
    }
}
