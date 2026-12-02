package com.example.rescueserver.auth;

import com.example.rescueserver.user.Role;

import org.springframework.security.oauth2.jwt.Jwt;

/** Người đang gọi API, đọc từ JWT đã được kiểm. Controller nhận {@code @AuthenticationPrincipal Jwt} rồi gọi {@link #from}. */
public record CurrentUser(Long id, Role role, Long companyId) {

    public static CurrentUser from(Jwt jwt) {
        Object companyId = jwt.getClaim(TokenService.CLAIM_COMPANY_ID);
        return new CurrentUser(
                Long.valueOf(jwt.getSubject()),
                Role.valueOf(jwt.getClaimAsString(TokenService.CLAIM_ROLE)),
                companyId == null ? null : Long.valueOf(companyId.toString()));
    }
}
