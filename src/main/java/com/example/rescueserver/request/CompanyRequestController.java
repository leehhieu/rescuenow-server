package com.example.rescueserver.request;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.request.dto.AcceptRequest;
import com.example.rescueserver.request.dto.CompanyRequestDetailDto;
import com.example.rescueserver.request.dto.CompanyRequestSummaryDto;
import com.example.rescueserver.request.dto.CompleteRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/company/requests")
@Tag(name = "Công ty — xử lý yêu cầu cứu hộ")
public class CompanyRequestController {

    private final RequestHandlingService handlingService;

    public CompanyRequestController(RequestHandlingService handlingService) {
        this.handlingService = handlingService;
    }

    @GetMapping
    @Operation(summary = "Yêu cầu gửi tới công ty theo nhóm (UC-21): PENDING (khẩn cấp lên đầu), ACTIVE, DONE "
            + "(mới nhất, tối đa 50); công ty chưa duyệt / bị từ chối → 403")
    public List<CompanyRequestSummaryDto> list(@AuthenticationPrincipal Jwt jwt,
                                               @RequestParam(defaultValue = "PENDING") RequestGroup group) {
        return handlingService.list(CurrentUser.from(jwt), group);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết yêu cầu (UC-21); thông tin người dùng chỉ có sau khi đã nhận")
    public CompanyRequestDetailDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return handlingService.get(CurrentUser.from(jwt), id);
    }

    @PostMapping("/{id}/accept")
    @Operation(summary = "Nhận yêu cầu: chọn xe AVAILABLE, nhập nhân viên, ETA (UC-22, BR-07); "
            + "chỉ công ty đã duyệt; hai bên cùng sửa → 409 CONCURRENT_UPDATE")
    public CompanyRequestDetailDto accept(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                          @Valid @RequestBody AcceptRequest body) {
        return handlingService.accept(CurrentUser.from(jwt), id, body);
    }

    @PostMapping("/{id}/start")
    @Operation(summary = "Đã đến hiện trường, bắt đầu xử lý (UC-23)")
    public CompanyRequestDetailDto start(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return handlingService.start(CurrentUser.from(jwt), id);
    }

    @PostMapping("/{id}/complete")
    @Operation(summary = "Hoàn tất, ghi nhận giá cuối thu tiền mặt (UC-24); xe về AVAILABLE")
    public CompanyRequestDetailDto complete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                            @Valid @RequestBody CompleteRequest body) {
        return handlingService.complete(CurrentUser.from(jwt), id, body);
    }
}
