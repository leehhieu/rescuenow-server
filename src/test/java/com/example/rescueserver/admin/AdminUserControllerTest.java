package com.example.rescueserver.admin;

import static org.hamcrest.Matchers.hasSize;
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

/** UC-41: admin tìm, khoá / mở tài khoản. */
class AdminUserControllerTest extends IntegrationTestBase {

    private User admin;
    private String adminToken;

    @BeforeEach
    void setUp() {
        admin = createUser("0900000001", Role.ADMIN);
        adminToken = tokenFor(admin);
    }

    @Test
    void lockUser_oldTokenGets403_unlockRestoresAccess() throws Exception {
        User user = createUser("0911111111", Role.USER);
        String userToken = tokenFor(user);

        call(post("/api/admin/users/" + user.getId() + "/lock"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("LOCKED"));
        call(get("/api/me"), userToken, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCOUNT_LOCKED"));

        call(post("/api/admin/users/" + user.getId() + "/unlock"), adminToken, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        call(get("/api/me"), userToken, null).andExpect(status().isOk());
    }

    @Test
    void lockAdmin_returns403() throws Exception {
        call(post("/api/admin/users/" + admin.getId() + "/lock"), adminToken, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("Không thể khoá tài khoản quản trị"));
    }

    @Test
    void search_byPartialPhoneNameAndRole() throws Exception {
        userRepository.save(new User("Nguyễn Văn An", "0911111111", null, "x", Role.USER, clock.instant()));
        userRepository.save(new User("Trần Thị Bình", "0911111112", null, "x", Role.USER, clock.instant()));
        createCompanyAccount("0922222201", CompanyStatus.APPROVED);

        call(get("/api/admin/users").param("q", "1111112"), adminToken, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Trần Thị Bình"));
        call(get("/api/admin/users").param("q", "VĂN AN"), adminToken, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].phone").value("0911111111"));
        call(get("/api/admin/users").param("role", "COMPANY"), adminToken, null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].companyName").value("Công ty 0922222201"));
        call(get("/api/admin/users"), adminToken, null).andExpect(jsonPath("$", hasSize(4)));
    }

    @Test
    void search_percentSignIsLiteral() throws Exception {
        userRepository.save(new User("Nguyễn Văn An", "0911111111", null, "x", Role.USER, clock.instant()));

        call(get("/api/admin/users").param("q", "%"), adminToken, null)
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
