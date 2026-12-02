package com.example.rescueserver.admin;

import java.util.List;

import com.example.rescueserver.admin.dto.AdminCompanyDto;
import com.example.rescueserver.admin.dto.AdminNoteRequest;
import com.example.rescueserver.company.CompanyStatus;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/companies")
@Tag(name = "Quản trị — công ty")
public class AdminCompanyController {

    private final AdminService adminService;

    public AdminCompanyController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @Operation(summary = "Danh sách công ty, lọc theo trạng thái (UC-40)")
    public List<AdminCompanyDto> list(@RequestParam(required = false) CompanyStatus status) {
        return adminService.listCompanies(status);
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Duyệt công ty đang chờ (UC-40, BR-01)")
    public AdminCompanyDto approve(@PathVariable Long id) {
        return adminService.approve(id);
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Từ chối công ty đang chờ, bắt buộc ghi lý do (UC-40, BR-01)")
    public AdminCompanyDto reject(@PathVariable Long id, @Valid @RequestBody AdminNoteRequest request) {
        return adminService.reject(id, request.note());
    }

    @PostMapping("/{id}/suspend")
    @Operation(summary = "Tạm khoá công ty đang hoạt động, bắt buộc ghi lý do (UC-40, BR-01)")
    public AdminCompanyDto suspend(@PathVariable Long id, @Valid @RequestBody AdminNoteRequest request) {
        return adminService.suspend(id, request.note());
    }

    @PostMapping("/{id}/reactivate")
    @Operation(summary = "Mở lại công ty đang bị tạm khoá (UC-40, BR-01)")
    public AdminCompanyDto reactivate(@PathVariable Long id) {
        return adminService.reactivate(id);
    }
}
