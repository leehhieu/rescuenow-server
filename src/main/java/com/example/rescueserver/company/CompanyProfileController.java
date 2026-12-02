package com.example.rescueserver.company;

import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.company.dto.CompanyProfileDto;
import com.example.rescueserver.company.dto.CompanyProfileUpdateRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/company/profile")
@Tag(name = "Công ty — hồ sơ")
public class CompanyProfileController {

    private final CompanyProfileService profileService;

    public CompanyProfileController(CompanyProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    @Operation(summary = "Xem hồ sơ công ty (UC-34)")
    public CompanyProfileDto get(@AuthenticationPrincipal Jwt jwt) {
        return profileService.get(CurrentUser.from(jwt));
    }

    @PutMapping
    @Operation(summary = "Sửa hồ sơ công ty (UC-34) — không sửa mã số DN và trạng thái")
    public CompanyProfileDto update(@AuthenticationPrincipal Jwt jwt,
                                    @Valid @RequestBody CompanyProfileUpdateRequest request) {
        return profileService.update(CurrentUser.from(jwt), request);
    }
}
