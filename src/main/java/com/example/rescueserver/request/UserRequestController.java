package com.example.rescueserver.request;

import java.util.List;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.request.dto.CancelRequest;
import com.example.rescueserver.request.dto.CreateRescueRequest;
import com.example.rescueserver.request.dto.RequestDetailDto;
import com.example.rescueserver.request.dto.RequestSummaryDto;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/requests")
@Tag(name = "Người dùng — yêu cầu cứu hộ")
public class UserRequestController {

    private final RescueRequestService requestService;

    public UserRequestController(RescueRequestService requestService) {
        this.requestService = requestService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Gửi yêu cầu cứu hộ (UC-10) — tham chiếu classificationId; server tự tính khoảng cách, "
            + "giá (BR-11), ETA; 422 nếu đang có yêu cầu mở (BR-04) hoặc công ty không còn phù hợp (BR-03)")
    public RequestDetailDto create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateRescueRequest body) {
        return requestService.create(CurrentUser.from(jwt), body);
    }

    @GetMapping("/me")
    @Operation(summary = "Lịch sử yêu cầu của tôi, mới nhất trước, tối đa 50 (UC-16)")
    public List<RequestSummaryDto> mine(@AuthenticationPrincipal Jwt jwt) {
        return requestService.listMine(CurrentUser.from(jwt));
    }

    @GetMapping("/me/active")
    @Operation(summary = "Yêu cầu đang mở (PENDING / ACCEPTED / IN_PROGRESS); 204 nếu không có")
    public ResponseEntity<RequestDetailDto> active(@AuthenticationPrincipal Jwt jwt) {
        return requestService.active(CurrentUser.from(jwt))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết + dòng thời gian trạng thái (UC-13); không phải của mình → 404")
    public RequestDetailDto get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return requestService.get(CurrentUser.from(jwt), id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Huỷ yêu cầu (UC-14) — chỉ khi đang chờ tiếp nhận (BR-05), khác → 409")
    public RequestDetailDto cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
                                   @Valid @RequestBody(required = false) CancelRequest body) {
        return requestService.cancel(CurrentUser.from(jwt), id, body == null ? null : body.reason());
    }
}
