package com.example.rescueserver.auth;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.config.JwtProperties;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtEncoder;

/** NFR-01 (JWT 24 h), NFR-02 (phân quyền theo vai trò, chặn tài khoản bị khoá). */
class SecurityTest extends IntegrationTestBase {

    @Autowired
    private JwtEncoder jwtEncoder;
    @Autowired
    private JwtProperties jwtProperties;

    @Test
    void me_withoutToken_returns401Json() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Vui lòng đăng nhập để tiếp tục"))
                .andExpect(jsonPath("$.details").value(nullValue()));
    }

    @Test
    void me_withGarbageToken_returns401() throws Exception {
        mvc.perform(get("/api/me").header("Authorization", bearer("khong.phai.jwt")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message")
                        .value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn, vui lòng đăng nhập lại"));
    }

    @Test
    void me_withValidToken_returnsUserDto() throws Exception {
        User user = createUser("0911111111", Role.USER);

        mvc.perform(get("/api/me").header("Authorization", bearer(tokenFor(user))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(user.getId()))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.companyId").value(nullValue()))
                .andExpect(jsonPath("$.companyName").value(nullValue()))
                .andExpect(jsonPath("$.companyStatus").value(nullValue()));
    }

    @Test
    void expiredToken_returns401() throws Exception {
        User user = createUser("0911111111", Role.USER);
        // Phát hành token 25 giờ trước → đã quá hạn 24 h
        TokenService pastTokenService =
                new TokenService(jwtEncoder, jwtProperties, Clock.offset(clock, Duration.ofHours(-25)));
        String expired = pastTokenService.issue(user).token();

        mvc.perform(get("/api/me").header("Authorization", bearer(expired)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message")
                        .value("Phiên đăng nhập không hợp lệ hoặc đã hết hạn, vui lòng đăng nhập lại"));
    }

    @Test
    void tokenStillValidJustBeforeTtl() throws Exception {
        User user = createUser("0911111111", Role.USER);
        TokenService almostExpired =
                new TokenService(jwtEncoder, jwtProperties, Clock.offset(clock, Duration.ofHours(-23)));

        mvc.perform(get("/api/me").header("Authorization", bearer(almostExpired.issue(user).token())))
                .andExpect(status().isOk());
    }

    @Test
    void userLockedAfterTokenIssued_returns403AccountLocked() throws Exception {
        User user = createUser("0911111111", Role.USER);
        String token = tokenFor(user);
        user.lock();
        userRepository.save(user);

        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void userDeletedAfterTokenIssued_returns401() throws Exception {
        User user = createUser("0911111111", Role.USER);
        String token = tokenFor(user);
        userRepository.delete(user);

        mvc.perform(get("/api/me").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void userToken_onCompanyAndAdminPaths_returns403() throws Exception {
        String token = tokenFor(createUser("0911111111", Role.USER));

        mvc.perform(get("/api/company/requests").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get("/api/admin/users").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void companyToken_onUserPaths_returns403() throws Exception {
        String token = tokenFor(createUser("0922222201", Role.COMPANY));

        mvc.perform(get("/api/requests/me").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void adminToken_onUnknownAdminPath_passesAuthorizationAndReturns404Json() throws Exception {
        String token = tokenFor(createUser("0900000001", Role.ADMIN));

        mvc.perform(get("/api/admin/khong-ton-tai").header("Authorization", bearer(token)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
