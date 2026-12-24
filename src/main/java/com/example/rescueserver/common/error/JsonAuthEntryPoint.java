package com.example.rescueserver.common.error;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Thiếu / sai / hết hạn token → 401 {@code UNAUTHORIZED} đúng dạng lỗi chung. Không gửi token (chưa đăng nhập) có thông
 * báo riêng, vì "phiên đã hết hạn" sai nghĩa với người chưa từng đăng nhập (QA-07).
 */
@Component
public class JsonAuthEntryPoint implements AuthenticationEntryPoint {

    static final String LOGIN_REQUIRED = "Vui lòng đăng nhập để tiếp tục";

    private final ErrorResponseWriter writer;

    public JsonAuthEntryPoint(ErrorResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (authException instanceof InsufficientAuthenticationException) {
            writer.write(response, ErrorCode.UNAUTHORIZED, LOGIN_REQUIRED);
        } else {
            writer.write(response, ErrorCode.UNAUTHORIZED);
        }
    }
}
