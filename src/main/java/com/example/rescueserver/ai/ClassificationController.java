package com.example.rescueserver.ai;

import com.example.rescueserver.ai.dto.ClassificationDto;
import com.example.rescueserver.ai.dto.ClassifyRequest;
import com.example.rescueserver.auth.CurrentUser;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Người dùng — phân tích sự cố (AI)")
public class ClassificationController {

    private final ClassificationService classificationService;

    public ClassificationController(ClassificationService classificationService) {
        this.classificationService = classificationService;
    }

    @PostMapping("/api/requests/classify")
    @Operation(summary = "Phân tích mô tả sự cố bằng AI (UC-11) — gợi ý loại, mức khẩn cấp, dịch vụ; "
            + "LLM lỗi/chậm thì dùng luật (source = RULE), không bao giờ lỗi vì AI")
    public ClassificationDto classify(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ClassifyRequest request) {
        return classificationService.classify(CurrentUser.from(jwt), request);
    }
}
