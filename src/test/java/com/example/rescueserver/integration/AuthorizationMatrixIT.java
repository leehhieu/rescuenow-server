package com.example.rescueserver.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.integration.ApiTestClient.Response;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * NFR-02: ma trận phân quyền theo Plan/02-api.md mục 4 — mỗi đường dẫn đại diện × (không token, USER, COMPANY, ADMIN)
 * → mã HTTP mong đợi. Cùng các ca đặc biệt: token sai, tài khoản bị khoá, công ty chưa duyệt.
 */
class AuthorizationMatrixIT extends IntegrationFlowBase {

    private static final String SEARCH_BODY = """
            {"serviceCode": "TIRE_REPAIR", "vehicleType": "MOTORBIKE", "lat": 21.0050, "lng": 105.8430}
            """;

    private String userToken;
    private String companyToken;
    private String adminToken;

    @BeforeEach
    void setUp() {
        userToken = tokenFor(createUser("0911111111", Role.USER));
        companyToken = tokenFor(createCompanyAccount("0922222201", CompanyStatus.APPROVED));
        adminToken = tokenFor(createUser("0900000001", Role.ADMIN));
    }

    private Response call(String method, String path, String token) {
        return switch (method) {
            case "GET" -> api.get(path, token);
            case "POST" -> api.post(path, token, path.equals("/api/matching/search") ? SEARCH_BODY : null);
            default -> throw new IllegalArgumentException(method);
        };
    }

    @ParameterizedTest(name = "{0} {1} → không token {2} · USER {3} · COMPANY {4} · ADMIN {5}")
    @CsvSource({
            // Công khai
            "GET,  /api/locations,           200, 200, 200, 200",
            "GET,  /v3/api-docs,             200, 200, 200, 200",
            // Mọi tài khoản đã đăng nhập
            "GET,  /api/me,                  401, 200, 200, 200",
            // USER
            "GET,  /api/requests/me,         401, 200, 403, 403",
            "GET,  /api/requests/me/active,  401, 204, 403, 403",
            "POST, /api/matching/search,     401, 200, 403, 403",
            // COMPANY
            "GET,  /api/company/profile,     401, 403, 200, 403",
            "GET,  /api/company/requests,    401, 403, 200, 403",
            "GET,  /api/company/stats,       401, 403, 200, 403",
            // ADMIN
            "GET,  /api/admin/companies,     401, 403, 403, 200",
            "GET,  /api/admin/users,         401, 403, 403, 200",
            "GET,  /api/admin/reviews,       401, 403, 403, 200",
            "GET,  /api/admin/stats,         401, 403, 403, 200",
            "GET,  /api/admin/ai-metrics,    401, 403, 403, 200"})
    void roleMatrix(String method, String path, int anonymous, int user, int company, int admin) {
        assertThat(call(method, path, null).status()).as("không token").isEqualTo(anonymous);
        assertThat(call(method, path, userToken).status()).as("USER").isEqualTo(user);
        assertThat(call(method, path, companyToken).status()).as("COMPANY").isEqualTo(company);
        assertThat(call(method, path, adminToken).status()).as("ADMIN").isEqualTo(admin);
    }

    @Test
    void deniedResponses_useUnifiedErrorBody() {
        Response anonymous = api.get("/api/requests/me", null);
        assertThat((String) anonymous.json("$.code")).isEqualTo("UNAUTHORIZED");
        Response wrongRole = api.get("/api/admin/stats", userToken);
        assertThat((String) wrongRole.json("$.code")).isEqualTo("FORBIDDEN");
    }

    @Test
    void tamperedToken_returns401() {
        String tampered = userToken.substring(0, userToken.length() - 2) + "xx";
        assertThat(api.get("/api/me", tampered).status()).isEqualTo(401);
    }

    @Test
    void lockedAccount_isRejectedEvenWithValidToken() {
        User locked = createUser("0911111119", Role.USER);
        String token = tokenFor(locked);
        api.post("/api/admin/users/" + locked.getId() + "/lock", adminToken, null).expect(200);

        Response response = api.get("/api/requests/me", token);
        assertThat(response.status()).isEqualTo(403);
        assertThat((String) response.json("$.code")).isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    void pendingCompany_canSeeProfileAndStats_butNotRequests() {
        String pending = tokenFor(createCompanyAccount("0922222202", CompanyStatus.PENDING));

        assertThat(api.get("/api/company/profile", pending).status()).isEqualTo(200);
        assertThat(api.get("/api/company/stats", pending).status()).isEqualTo(200);
        Response requests = api.get("/api/company/requests", pending);
        assertThat(requests.status()).isEqualTo(403);
        assertThat((String) requests.json("$.code")).isEqualTo("COMPANY_NOT_APPROVED");
    }
}
