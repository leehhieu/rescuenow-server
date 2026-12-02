package com.example.rescueserver.admin;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-40, BR-01: admin duyệt / từ chối / tạm khoá / mở lại công ty. */
class AdminCompanyControllerTest extends IntegrationTestBase {

    private String adminToken;

    @BeforeEach
    void setUp() {
        adminToken = tokenFor(createUser("0900000001", Role.ADMIN));
    }

    private Long companyIdOf(User account) {
        return account.getCompany().getId();
    }

    @Test
    void listByStatus_includesAccountInfo() throws Exception {
        createCompanyAccount("0922222201", CompanyStatus.APPROVED);
        createCompanyAccount("0922222207", CompanyStatus.PENDING);

        call(get("/api/admin/companies").param("status", "PENDING"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].accountPhone").value("0922222207"))
                .andExpect(jsonPath("$[0].accountName").value("Quản lý 0922222207"));
        call(get("/api/admin/companies"), adminToken, null).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void approvePending_companySeesApprovedOnMe() throws Exception {
        User account = createCompanyAccount("0922222207", CompanyStatus.PENDING);

        call(post("/api/admin/companies/" + companyIdOf(account) + "/approve"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        call(get("/api/me"), tokenFor(account), null)
                .andExpect(jsonPath("$.companyStatus").value("APPROVED"));
    }

    @Test
    void rejectWithoutNote_returns400_withNoteSucceeds() throws Exception {
        Long id = companyIdOf(createCompanyAccount("0922222207", CompanyStatus.PENDING));

        call(post("/api/admin/companies/" + id + "/reject"), adminToken, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.note").value("Vui lòng nhập lý do (5–255 ký tự)"));
        // 4 ký tự (sau trim) → dưới giới hạn 5
        call(post("/api/admin/companies/" + id + "/reject"), adminToken, "{\"note\": \"  Sai.  \"}")
                .andExpect(status().isBadRequest());
        // Đúng 5 ký tự → hợp lệ (biên dưới)
        call(post("/api/admin/companies/" + id + "/reject"), adminToken, "{\"note\": \"Thiếu\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.statusNote").value("Thiếu"));
    }

    @Test
    void suspendPending_returns409() throws Exception {
        Long id = companyIdOf(createCompanyAccount("0922222207", CompanyStatus.PENDING));

        call(post("/api/admin/companies/" + id + "/suspend"), adminToken, "{\"note\": \"Nhiều phản ánh\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE_TRANSITION"));
    }

    @Test
    void suspendThenReactivate_clearsNote() throws Exception {
        Long id = companyIdOf(createCompanyAccount("0922222201", CompanyStatus.APPROVED));

        call(post("/api/admin/companies/" + id + "/suspend"), adminToken, "{\"note\": \"Nhiều phản ánh về giá\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUSPENDED"))
                .andExpect(jsonPath("$.statusNote").value("Nhiều phản ánh về giá"));
        call(post("/api/admin/companies/" + id + "/reactivate"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.statusNote").value(nullValue()));
    }

    @Test
    void unknownCompany_returns404() throws Exception {
        call(post("/api/admin/companies/999999/approve"), adminToken, null)
                .andExpect(status().isNotFound());
    }

    @Test
    void userAndCompanyTokens_returns403() throws Exception {
        User company = createCompanyAccount("0922222201", CompanyStatus.APPROVED);
        String userToken = tokenFor(createUser("0911111111", Role.USER));

        call(get("/api/admin/companies"), userToken, null).andExpect(status().isForbidden());
        call(post("/api/admin/companies/" + companyIdOf(company) + "/approve"), tokenFor(company), null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
