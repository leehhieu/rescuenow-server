package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import com.example.rescueserver.IntegrationTestBase;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.company.CompanyStatus;
import com.example.rescueserver.user.Role;
import com.example.rescueserver.user.User;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** UC-11 qua HTTP, không có API key (application-test.properties) → chế độ suy giảm. */
class ClassificationControllerTest extends IntegrationTestBase {

    private static final String URL = "/api/requests/classify";
    private static final String TIRE = "Xe máy bị thủng lốp trước cổng trường, không dắt được";

    private User user;
    private String token;

    @BeforeEach
    void setUp() {
        user = createUser("0911111101", Role.USER);
        token = tokenFor(user);
    }

    private static String body(String description, String vehicleType) {
        String desc = description == null ? "null" : "\"" + description + "\"";
        String type = vehicleType == null ? "null" : "\"" + vehicleType + "\"";
        return "{\"description\": %s, \"vehicleType\": %s}".formatted(desc, type);
    }

    @Test
    void noApiKey_returnsRuleResult_andLogsFallbackReason() throws Exception {
        call(post(URL), token, body(TIRE, "MOTORBIKE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.classificationId").isNumber())
                .andExpect(jsonPath("$.category").value("TIRE"))
                .andExpect(jsonPath("$.urgency").value("MEDIUM"))
                .andExpect(jsonPath("$.suggestedServices[0]").value("TIRE_REPAIR"))
                .andExpect(jsonPath("$.lowConfidence").value(false))
                .andExpect(jsonPath("$.source").value("RULE"))
                .andExpect(jsonPath("$.explanation").value(org.hamcrest.Matchers.containsString("thủng lốp")));

        List<AiClassificationLog> logs = aiLogRepository.findAll();
        assertThat(logs).hasSize(1);
        AiClassificationLog log = logs.getFirst();
        assertThat(log.getSource()).isEqualTo(AiSource.RULE);
        assertThat(log.getFallbackReason()).isEqualTo(FallbackReason.LLM_DISABLED);
        assertThat(log.getCategory()).isEqualTo(IncidentCategory.TIRE);
        assertThat(log.getVehicleType()).isEqualTo(VehicleType.MOTORBIKE);
        assertThat(log.getLatencyMs()).isGreaterThanOrEqualTo(0).isLessThan(1000);
        assertThat(log.getCreatedAt()).isNotNull();
    }

    @Test
    void log_doesNotContainOriginalDescription() throws Exception {
        call(post(URL), token, body(TIRE, "MOTORBIKE")).andExpect(status().isOk());

        AiClassificationLog log = aiLogRepository.findAll().getFirst();
        assertThat(log.getInputHash()).hasSize(64).isEqualTo(TextNormalizer.inputHash(TIRE, VehicleType.MOTORBIKE));
        assertThat(log.getResultJson()).doesNotContain("cổng trường").doesNotContain(TIRE)
                .contains("\"category\":\"TIRE\"");
    }

    @Test
    void vagueDescription_isLowConfidence() throws Exception {
        call(post(URL), token, body("Xe của tôi lạ lắm, không biết bị sao", "CAR"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.category").value("OTHER"))
                .andExpect(jsonPath("$.confidence").value(0.3))
                .andExpect(jsonPath("$.lowConfidence").value(true));
    }

    @Test
    void tooShortDescription_returns400() throws Exception {
        call(post(URL), token, body("  hỏng  ", "MOTORBIKE"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.details.description").value("Mô tả sự cố phải từ 10 đến 1000 ký tự"));
        assertThat(aiLogRepository.count()).isZero();
    }

    @Test
    void tooLongOrMissingFields_return400() throws Exception {
        call(post(URL), token, body("a".repeat(1001), "CAR"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.description").exists());
        call(post(URL), token, body(null, null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.description").exists())
                .andExpect(jsonPath("$.details.vehicleType").value("Vui lòng chọn loại xe"));
    }

    @Test
    void companyAccount_returns403() throws Exception {
        String companyToken = tokenFor(createCompanyAccount("0922222201", CompanyStatus.APPROVED));
        call(post(URL), companyToken, body(TIRE, "MOTORBIKE"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    void noToken_returns401() throws Exception {
        call(post(URL), null, body(TIRE, "MOTORBIKE")).andExpect(status().isUnauthorized());
    }
}
