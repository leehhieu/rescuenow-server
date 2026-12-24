package com.example.rescueserver.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** UC-01 (đăng ký USER), UC-02 (đăng nhập), NFR-01 (BCrypt), NFR-03 (validate). */
class AuthControllerTest extends IntegrationTestBase {

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private static String registerJson(String fullName, String phone, String email, String password) {
        return """
                {"fullName": %s, "phone": %s, "email": %s, "password": %s}
                """.formatted(q(fullName), q(phone), q(email), q(password));
    }

    private static String loginJson(String phone, String password) {
        return """
                {"phone": %s, "password": %s}
                """.formatted(q(phone), q(password));
    }

    private static String q(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }

    @Test
    void register_valid_returns201AndStoresBcryptHash() throws Exception {
        postJson("/api/auth/register", registerJson("  Nguyễn Văn An  ", "0911111111", "  ", "matkhau1"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fullName").value("Nguyễn Văn An"))
                .andExpect(jsonPath("$.role").value("USER"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.email").value(nullValue()))
                .andExpect(jsonPath("$.companyId").value(nullValue()))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        User saved = userRepository.findByPhone("0911111111").orElseThrow();
        assertThat(saved.getPasswordHash()).startsWith("$2").isNotEqualTo("matkhau1");
        assertThat(passwordEncoder.matches("matkhau1", saved.getPasswordHash())).isTrue();
    }

    @Test
    void register_invalidPhone_returns400WithFieldDetail() throws Exception {
        postJson("/api/auth/register", registerJson("Nguyễn Văn An", "1911111111", null, "matkhau1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value("Dữ liệu không hợp lệ"))
                .andExpect(jsonPath("$.details.phone").value("Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0"));
    }

    @Test
    void register_passwordFiveChars_returns400() throws Exception {
        postJson("/api/auth/register", registerJson("Nguyễn Văn An", "0911111111", null, "12345"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.password").value("Mật khẩu phải từ 6 đến 64 ký tự"));
    }

    @Test
    void register_passwordSixChars_isAccepted() throws Exception {
        postJson("/api/auth/register", registerJson("Nguyễn Văn An", "0911111111", null, "123456"))
                .andExpect(status().isCreated());
    }

    @Test
    void register_missingFieldsAndBadEmail_reportsEveryField() throws Exception {
        postJson("/api/auth/register", registerJson("A", null, "khong-phai-email", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.fullName").value("Họ tên phải từ 2 đến 100 ký tự"))
                .andExpect(jsonPath("$.details.phone").exists())
                .andExpect(jsonPath("$.details.email").value("Email không hợp lệ"))
                .andExpect(jsonPath("$.details.password").exists());
    }

    @Test
    void register_duplicatePhone_returns409() throws Exception {
        createUser("0911111111", Role.USER);

        postJson("/api/auth/register", registerJson("Người khác", "0911111111", null, "matkhau1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.message").value("Số điện thoại đã được đăng ký"))
                .andExpect(jsonPath("$.details.phone").value("Số điện thoại đã được đăng ký"));
    }

    @Test
    void register_duplicateEmail_returns409() throws Exception {
        postJson("/api/auth/register", registerJson("Người thứ nhất", "0911111111", "an@example.com", "matkhau1"))
                .andExpect(status().isCreated());

        postJson("/api/auth/register", registerJson("Người thứ hai", "0911111112", "an@example.com", "matkhau1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.message").value("Email đã được đăng ký"))
                .andExpect(jsonPath("$.details.email").value("Email đã được đăng ký"));
    }

    @Test
    void register_malformedJson_returns400MalformedRequest() throws Exception {
        postJson("/api/auth/register", "{\"fullName\": ")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MALFORMED_REQUEST"));
    }

    @Test
    void login_correct_returnsTokenThatWorks() throws Exception {
        createUser("0911111111", Role.USER);

        String body = postJson("/api/auth/login", loginJson("0911111111", PASSWORD))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(not(emptyString())))
                .andExpect(jsonPath("$.expiresAt").value(endsWith("Z")))
                .andExpect(jsonPath("$.user.phone").value("0911111111"))
                .andExpect(jsonPath("$.user.role").value("USER"))
                .andReturn().getResponse().getContentAsString();

        String token = body.replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/me")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("0911111111"));
    }

    @Test
    void login_wrongPasswordAndUnknownPhone_giveSameResponse() throws Exception {
        createUser("0911111111", Role.USER);

        String wrongPassword = postJson("/api/auth/login", loginJson("0911111111", "sai-mat-khau"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"))
                .andExpect(jsonPath("$.message").value("Số điện thoại hoặc mật khẩu không đúng"))
                .andReturn().getResponse().getContentAsString();

        String unknownPhone = postJson("/api/auth/login", loginJson("0999999999", PASSWORD))
                .andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString();

        assertThat(unknownPhone).isEqualTo(wrongPassword);
    }

    @Test
    void login_lockedAccount_returns403() throws Exception {
        User user = createUser("0911111111", Role.USER);
        user.lock();
        userRepository.save(user);

        postJson("/api/auth/login", loginJson("0911111111", PASSWORD))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));
    }

    @Test
    void login_lockedAccountWithWrongPassword_doesNotRevealLock() throws Exception {
        User user = createUser("0911111111", Role.USER);
        user.lock();
        userRepository.save(user);

        postJson("/api/auth/login", loginJson("0911111111", "sai-mat-khau"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("BAD_CREDENTIALS"));
    }
}
