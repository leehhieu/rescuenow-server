package com.example.rescueserver.stats;

import com.example.rescueserver.stats.dto.AdminStatsDto;
import com.example.rescueserver.stats.dto.AiMetricsDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Quản trị — thống kê")
public class AdminStatsController {

    private final StatsService statsService;
    private final AiMetricsService aiMetricsService;

    public AdminStatsController(StatsService statsService, AiMetricsService aiMetricsService) {
        this.statsService = statsService;
        this.aiMetricsService = aiMetricsService;
    }

    @GetMapping("/api/admin/stats")
    @Operation(summary = "Thống kê hệ thống (UC-43): yêu cầu theo trạng thái / dịch vụ, tỉ lệ nhận / hết hạn, thời gian "
            + "phản hồi TB, điểm hài lòng TB, tài khoản theo vai trò, công ty theo trạng thái")
    public AdminStatsDto stats() {
        return statsService.adminStats();
    }

    @GetMapping("/api/admin/ai-metrics")
    @Operation(summary = "Chỉ số AI (UC-44): nguồn phân loại, tỉ lệ và lý do fallback, độ trễ TB / p95, tỉ lệ độ tin "
            + "cậy thấp, tỉ lệ người dùng sửa gợi ý AI")
    public AiMetricsDto aiMetrics() {
        return aiMetricsService.metrics();
    }
}
