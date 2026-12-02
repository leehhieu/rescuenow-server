package com.example.rescueserver.admin;

import java.util.List;

import com.example.rescueserver.admin.dto.AdminReviewDto;
import com.example.rescueserver.review.ReviewService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/reviews")
@Tag(name = "Quản trị — kiểm duyệt đánh giá")
public class AdminReviewController {

    private final ReviewService reviewService;

    public AdminReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @GetMapping
    @Operation(summary = "Danh sách đánh giá, lọc ẩn/hiện, mới nhất trước, tối đa 100 (UC-42)")
    public List<AdminReviewDto> list(@RequestParam(required = false) Boolean hidden) {
        return reviewService.listForAdmin(hidden);
    }

    @PostMapping("/{id}/hide")
    @Operation(summary = "Ẩn đánh giá vi phạm — không còn tính vào điểm công ty (UC-42)")
    public AdminReviewDto hide(@PathVariable Long id) {
        return reviewService.hide(id);
    }

    @PostMapping("/{id}/unhide")
    @Operation(summary = "Hiện lại đánh giá — tính lại điểm công ty (UC-42)")
    public AdminReviewDto unhide(@PathVariable Long id) {
        return reviewService.unhide(id);
    }
}
