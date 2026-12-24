package com.example.rescueserver.company;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.Test;

/** UC-01 (COMPANY), BR-02 (hồ sơ bắt buộc), UC-34 (hồ sơ công ty). */
class CompanyRegistrationTest extends IntegrationTestBase {

    private static String body(String accountPhone, String licenseNo) {
        return """
                {"account": {"fullName": "Đỗ Văn Hùng", "phone": "%s", "email": null, "password": "matkhau1"},
                 "company": {"name": "Cứu hộ Quảng An", "licenseNo": "%s", "address": "18 Quảng An, Q. Tây Hồ",
                             "phone": "0981000009", "lat": 21.0450, "lng": 105.8380, "serviceRadiusKm": 10}}
                """.formatted(accountPhone, licenseNo);
    }

    @Test
    void missingCompanyFields_returns400PerField() throws Exception {
        String json = """
                {"account": {"fullName": "Đỗ Văn Hùng", "phone": "0922222209", "password": "matkhau1"},
                 "company": {"name": "Cứu hộ Quảng An"}}
                """;
        call(post("/api/companies/register"), null, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details['company.licenseNo']").exists())
                .andExpect(jsonPath("$.details['company.address']").exists())
                .andExpect(jsonPath("$.details['company.phone']").exists())
                .andExpect(jsonPath("$.details['company.lat']").value("Toạ độ phải nằm trong lãnh thổ Việt Nam"))
                .andExpect(jsonPath("$.details['company.serviceRadiusKm']").exists());
        assertThat(companyRepository.count()).isZero();
    }

    @Test
    void missingCompanyObject_returns400() throws Exception {
        call(post("/api/companies/register"), null,
                "{\"account\": {\"fullName\": \"Đỗ Văn Hùng\", \"phone\": \"0922222209\", \"password\": \"matkhau1\"}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.company").value("Vui lòng nhập thông tin công ty"));
    }

    @Test
    void badLicenseFormat_returns400() throws Exception {
        call(post("/api/companies/register"), null, body("0922222209", "12345"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details['company.licenseNo']")
                        .value("Mã số doanh nghiệp gồm 10 chữ số (chi nhánh thêm -xxx)"));
    }

    @Test
    void branchLicenseFormat_isAccepted() throws Exception {
        call(post("/api/companies/register"), null, body("0922222209", "0101000009-001"))
                .andExpect(status().isCreated());
    }

    @Test
    void duplicateLicense_returns409() throws Exception {
        call(post("/api/companies/register"), null, body("0922222209", "0101000009"))
                .andExpect(status().isCreated());

        call(post("/api/companies/register"), null, body("0922222210", "0101000009"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE"))
                .andExpect(jsonPath("$.message").value("Mã số doanh nghiệp đã được đăng ký"))
                .andExpect(jsonPath("$.details['company.licenseNo']").exists());
    }

    @Test
    void duplicateAccountPhone_returns409AndCreatesNoCompany() throws Exception {
        createUser("0922222209", Role.USER);

        call(post("/api/companies/register"), null, body("0922222209", "0101000009"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Số điện thoại đã được đăng ký"))
                .andExpect(jsonPath("$.details['account.phone']").value("Số điện thoại đã được đăng ký"));
        assertThat(companyRepository.count()).isZero();
    }

    @Test
    void success_createsPendingCompanyThatCanLogIn() throws Exception {
        call(post("/api/companies/register"), null, body("0922222209", "0101000009"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.companyId").isNumber())
                .andExpect(jsonPath("$.companyStatus").value("PENDING"));

        User account = userRepository.findByPhone("0922222209").orElseThrow();
        assertThat(account.getRole()).isEqualTo(Role.COMPANY);

        String loginJson = "{\"phone\": \"0922222209\", \"password\": \"matkhau1\"}";
        String token = mvc.perform(post("/api/auth/login")
                        .contentType("application/json").content(loginJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.companyStatus").value("PENDING"))
                .andReturn().getResponse().getContentAsString()
                .replaceAll(".*\"token\"\\s*:\\s*\"([^\"]+)\".*", "$1");

        call(get("/api/me"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("COMPANY"))
                .andExpect(jsonPath("$.companyName").value("Cứu hộ Quảng An"))
                .andExpect(jsonPath("$.companyStatus").value("PENDING"))
                .andExpect(jsonPath("$.companyStatusNote").value(nullValue()));

        // PENDING vẫn xem được hồ sơ của mình (Plan/02-api.md mục 4)
        call(get("/api/company/profile"), token, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licenseNo").value("0101000009"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void updateProfile_changesEditableFieldsButNotLicenseOrStatus() throws Exception {
        String token = tokenFor(createCompanyAccount("0922222209", CompanyStatus.PENDING));
        String json = """
                {"name": "Cứu hộ Quảng An Mới", "address": "20 Quảng An, Q. Tây Hồ", "phone": "02439000009",
                 "lat": 21.05, "lng": 105.84, "serviceRadiusKm": 20,
                 "licenseNo": "9999999999", "status": "APPROVED"}
                """;
        call(put("/api/company/profile"), token, json)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Cứu hộ Quảng An Mới"))
                .andExpect(jsonPath("$.phone").value("02439000009"))
                .andExpect(jsonPath("$.serviceRadiusKm").value(20.0))
                .andExpect(jsonPath("$.licenseNo").value("0122222209"))
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void updateProfile_radiusOutOfRange_returns400() throws Exception {
        String token = tokenFor(createCompanyAccount("0922222209", CompanyStatus.APPROVED));
        String json = """
                {"name": "Cứu hộ Quảng An", "address": "20 Quảng An, Q. Tây Hồ", "phone": "0981000009",
                 "lat": 21.05, "lng": 105.84, "serviceRadiusKm": 51}
                """;
        call(put("/api/company/profile"), token, json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.serviceRadiusKm").value("Bán kính phục vụ từ 1 đến 50 km"));
    }

    @Test
    void userToken_cannotReadCompanyProfile() throws Exception {
        call(get("/api/company/profile"), tokenFor(createUser("0911111111", Role.USER)), null)
                .andExpect(status().isForbidden());
    }
}
