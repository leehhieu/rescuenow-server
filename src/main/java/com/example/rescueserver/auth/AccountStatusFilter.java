package com.example.rescueserver.auth;

import java.io.IOException;
import java.util.Optional;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.example.rescueserver.common.error.ErrorCode;
import com.example.rescueserver.common.error.ErrorResponseWriter;
import com.example.rescueserver.user.User;
import com.example.rescueserver.user.UserRepository;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Chạy sau bộ lọc bearer token: JWT hợp lệ vẫn bị chặn nếu tài khoản đã bị xoá (401) hoặc bị khoá sau khi phát
 * token (403 {@code ACCOUNT_LOCKED}). Nhờ vậy admin khoá tài khoản có hiệu lực ngay, không phải chờ token hết hạn.
 *
 * <p>Không đăng ký thành bean để Spring Boot không tự gắn thêm vào chuỗi filter của servlet;
 * {@link SecurityConfig} tạo và gắn nó vào chuỗi của Spring Security.
 */
public class AccountStatusFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;
    private final ErrorResponseWriter errorWriter;

    public AccountStatusFilter(UserRepository userRepository, ErrorResponseWriter errorWriter) {
        this.userRepository = userRepository;
        this.errorWriter = errorWriter;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuth) {
            Optional<User> user = userRepository.findById(Long.valueOf(jwtAuth.getToken().getSubject()));
            if (user.isEmpty()) {
                SecurityContextHolder.clearContext();
                errorWriter.write(response, ErrorCode.UNAUTHORIZED);
                return;
            }
            if (user.get().isLocked()) {
                SecurityContextHolder.clearContext();
                errorWriter.write(response, ErrorCode.ACCOUNT_LOCKED);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
