package com.example.rescueserver.company;

import com.example.rescueserver.company.dto.CompanyRegistrationRequest;
import com.example.rescueserver.company.dto.CompanyRegistrationResponse;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Xác thực")
@SecurityRequirements // công khai
public class CompanyRegistrationController {

    private final CompanyRegistrationService registrationService;

    public CompanyRegistrationController(CompanyRegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/api/companies/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Đăng ký công ty cứu hộ kèm tài khoản quản lý (UC-01, BR-02) — công ty chờ admin duyệt")
    public CompanyRegistrationResponse register(@Valid @RequestBody CompanyRegistrationRequest request) {
        return registrationService.register(request);
    }
}
