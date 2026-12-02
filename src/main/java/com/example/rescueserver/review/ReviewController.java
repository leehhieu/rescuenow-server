package com.example.rescueserver.review;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.review.dto.ReviewDto;
import com.example.rescueserver.review.dto.ReviewRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Người dùng — đánh giá dịch vụ")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    @PostMapping("/api/requests/{id}/review")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Đánh giá 1–5 sao + bình luận (UC-15, BR-08) — chỉ khi đã hoàn tất, mỗi yêu cầu một lần")
    public ReviewDto create(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                            @Valid @RequestBody ReviewRequest body) {
        return reviewService.create(CurrentUser.from(jwt), id, body);
    }
}
