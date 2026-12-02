package com.example.rescueserver.admin;

import java.util.List;

import com.example.rescueserver.admin.dto.AdminUserDto;
import com.example.rescueserver.user.Role;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "Quản trị — tài khoản")
public class AdminUserController {

    private final AdminService adminService;

    public AdminUserController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping
    @Operation(summary = "Tìm tài khoản theo vai trò và một phần SĐT / họ tên, tối đa 100 (UC-41)")
    public List<AdminUserDto> search(@RequestParam(required = false) Role role,
                                     @RequestParam(required = false) String q) {
        return adminService.searchUsers(role, q);
    }

    @PostMapping("/{id}/lock")
    @Operation(summary = "Khoá tài khoản — có hiệu lực ngay với token đang dùng (UC-41)")
    public AdminUserDto lock(@PathVariable Long id) {
        return adminService.lock(id);
    }

    @PostMapping("/{id}/unlock")
    @Operation(summary = "Mở khoá tài khoản (UC-41)")
    public AdminUserDto unlock(@PathVariable Long id) {
        return adminService.unlock(id);
    }
}
