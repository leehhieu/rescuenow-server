package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.rescueserver.ai.AiChannel;
import com.example.rescueserver.ai.AiClassificationLog;
import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.RetrievalSource;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.common.validation.ValidationMessages;
import com.example.rescueserver.company.OfferedService;
import com.example.rescueserver.integration.FakeEmbeddingClient;
import com.example.rescueserver.integration.FakeLlmClient;
import com.example.rescueserver.integration.IntegrationTestConfig;
import com.example.rescueserver.request.RequestTestBase;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.ResultActions;

/** {@code POST /api/assistant/chat} (UC-17) trên toàn bộ ứng dụng, LLM và embedding giả. */
@Import(IntegrationTestConfig.class)
class AssistantControllerTest extends RequestTestBase {

    private static final String TIRE_TEXT = "Xe máy bị thủng lốp ở cổng trường, gọi tôi 0912345678";

    @Autowired
    private FakeLlmClient fakeLlm;
    @Autowired
    private FakeEmbeddingClient fakeEmbedding;

    private UserFixture user;
    private CompanyFixture company;

    @BeforeEach
    void setUp() {
        fakeLlm.reset();
        fakeEmbedding.reset();
        user = user("0911111111");
        company = company("0922222201");
    }

    private ResultActions chat(String token, String messagesJson) throws Exception {
        return call(post("/api/assistant/chat"), token, """
                {"messages": %s, "vehicleType": "MOTORBIKE", "lat": 21.0050, "lng": 105.8430}
                """.formatted(messagesJson));
    }

    private ResultActions chat(String userText) throws Exception {
        return chat(user.token(), "[{\"role\": \"USER\", \"text\": \"%s\"}]".formatted(userText));
    }

    private AiClassificationLog onlyLog() {
        assertThat(aiLogRepository.findAll()).hasSize(1);
        return aiLogRepository.findAll().getFirst();
    }

    @Test
    void llmAnswer_givesGuideSuggestionAndCompanyCards_andLogsWithoutText() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("1. Dắt xe vào lề.", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9, true,
                "tire-flat-motorbike"));

        chat(TIRE_TEXT)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value("1. Dắt xe vào lề."))
                .andExpect(jsonPath("$.source").value("LLM"))
                .andExpect(jsonPath("$.emergency").value(false))
                .andExpect(jsonPath("$.actions[0]").value("SHOW_COMPANIES"))
                .andExpect(jsonPath("$.suggestion.category").value("TIRE"))
                .andExpect(jsonPath("$.suggestion.serviceCode").value("TIRE_REPAIR"))
                .andExpect(jsonPath("$.suggestion.vehicleType").value("MOTORBIKE"))
                .andExpect(jsonPath("$.suggestion.lowConfidence").value(false))
                .andExpect(jsonPath("$.companies[0].companyId").value(company.company().getId()))
                .andExpect(jsonPath("$.companies[0].estimatedPrice").value(45_000))
                .andExpect(jsonPath("$.sources[0].id").value("tire-flat-motorbike"))
                .andExpect(jsonPath("$.classificationId").isNumber());

        AiClassificationLog log = onlyLog();
        assertThat(log.getChannel()).isEqualTo(AiChannel.CHAT);
        assertThat(log.getRetrievalSource()).isEqualTo(RetrievalSource.KEYWORD);
        assertThat(log.getSource()).isEqualTo(AiSource.LLM);
        assertThat(log.getResultJson()).doesNotContain("thủng").doesNotContain("0912345678");
        assertThat(fakeLlm.lastPrompt().userText()).contains("[SĐT]").doesNotContain("0912345678");
    }

    @Test
    void llmTimeout_answersInBasicMode_andStillShowsCompanies() throws Exception {
        fakeLlm.timeout();

        chat("Xe máy bị thủng lốp, cán đinh xẹp hẳn")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RULE"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith(FallbackAssistant.BASIC_MODE)))
                .andExpect(jsonPath("$.suggestion.category").value("TIRE"))
                .andExpect(jsonPath("$.companies[0].companyId").value(company.company().getId()));

        assertThat(onlyLog().getFallbackReason()).isEqualTo(FallbackReason.TIMEOUT);
    }

    /** QA-08, ADR-022: tin quá ngắn thì hỏi thêm, không tốn lượt gọi LLM / embedding, không tính là fallback. */
    @ParameterizedTest
    @ValueSource(strings = {"ab", "hi", "?", "alo"})
    void tooShortMessage_asksMore_withoutCallingLlm(String text) throws Exception {
        chat(text)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").value(FallbackAssistant.TOO_SHORT))
                .andExpect(jsonPath("$.source").value("RULE"))
                .andExpect(jsonPath("$.basicMode").value(false))
                .andExpect(jsonPath("$.actions.length()").value(1))
                .andExpect(jsonPath("$.actions[0]").value("ASK_MORE"))
                .andExpect(jsonPath("$.companies").isEmpty());

        assertThat(fakeLlm.calls()).isZero();
        assertThat(onlyLog().getFallbackReason()).isNull();
        assertThat(onlyLog().getRetrievalSource()).isEqualTo(RetrievalSource.NONE);
    }

    /** Lời kêu cứu ngắn không bị chặn bởi luật "tin quá ngắn". */
    @ParameterizedTest
    @ValueSource(strings = {"cháy", "Cứu!", "SOS", "114"})
    void shortDistressMessage_stillCallsLlm(String text) throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Rời xa xe ngay.", true, "OTHER", "CRITICAL", "TOWING", 0.8, true));

        chat(text)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("LLM"))
                .andExpect(jsonPath("$.emergency").value(true));
        assertThat(fakeLlm.calls()).isEqualTo(1);
    }

    /** Trả lời ngắn giữa cuộc trò chuyện đã có mô tả thì vẫn cần LLM hiểu ngữ cảnh. */
    @Test
    void shortReplyInsideConversation_stillCallsLlm() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Bạn thử đề lại nhé.", true, "ENGINE", "MEDIUM", "ONSITE_REPAIR", 0.8,
                true));

        chat(user.token(), """
                [{"role": "USER", "text": "Xe của tôi kêu lạ rồi dừng hẳn"},
                 {"role": "ASSISTANT", "text": "Xe còn đề được không?"},
                 {"role": "USER", "text": "có"}]
                """).andExpect(status().isOk()).andExpect(jsonPath("$.source").value("LLM"));
        assertThat(fakeLlm.calls()).isEqualTo(1);
    }

    /** Lỗi #18: gợi ý nhanh có sẵn trên app bấm lúc không có LLM vẫn phải ra thẻ công ty. */
    @ParameterizedTest
    @ValueSource(strings = {"Xe thủng lốp", "Xe không nổ máy", "Hết xăng", "Xe bị ngập nước"})
    void quickSuggestions_inBasicMode_showCompanies(String suggestion) throws Exception {
        fakeLlm.timeout();
        for (ServiceCode code : List.of(ServiceCode.FUEL_DELIVERY, ServiceCode.ONSITE_REPAIR)) {
            serviceRepository.save(new OfferedService(company.company(), code, VehicleType.MOTORBIKE, 50_000, 5_000, true));
        }

        chat(suggestion)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("RULE"))
                .andExpect(jsonPath("$.actions[0]").value("SHOW_COMPANIES"))
                .andExpect(jsonPath("$.companies[0].companyId").value(company.company().getId()));
    }

    @Test
    void invalidLlmJson_answersInBasicMode() throws Exception {
        fakeLlm.invalidJson();

        chat("Xe máy hết xăng giữa đường").andExpect(status().isOk()).andExpect(jsonPath("$.source").value("RULE"));
        assertThat(onlyLog().getFallbackReason()).isEqualTo(FallbackReason.INVALID_RESPONSE);
    }

    @Test
    void offTopic_hasNoSuggestionNoCompaniesNoClassificationId() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Mình chỉ hỗ trợ sự cố xe.", false, "OTHER", "MEDIUM", "ONSITE_REPAIR",
                0, false));

        chat("Kể cho tôi một chuyện cười")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestion").doesNotExist())
                .andExpect(jsonPath("$.classificationId").doesNotExist())
                .andExpect(jsonPath("$.companies").isEmpty())
                .andExpect(jsonPath("$.actions").isEmpty());
        assertThat(onlyLog().getChannel()).isEqualTo(AiChannel.CHAT);
    }

    @Test
    void danger_showsEmergencyFirst_evenIfLlmUnderrates() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Bạn chờ cứu hộ nhé.", true, "ACCIDENT", "HIGH", "TOWING", 0.9, true));

        chat("Va chạm với xe máy khác, có người bị thương chảy máu")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emergency").value(true))
                .andExpect(jsonPath("$.actions[0]").value("CALL_EMERGENCY"))
                .andExpect(jsonPath("$.suggestion.urgency").value("CRITICAL"))
                .andExpect(jsonPath("$.reply").value(org.hamcrest.Matchers.startsWith(
                        AssistantPostProcessor.EMERGENCY_LINE)));
    }

    @Test
    void lowConfidence_asksMore_withoutCompanies_BR10() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Xe bị sao vậy bạn?", true, "OTHER", "MEDIUM", "ONSITE_REPAIR", 0.4,
                true));

        chat("Xe tôi bị làm sao ấy")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actions[0]").value("ASK_MORE"))
                .andExpect(jsonPath("$.suggestion.lowConfidence").value(true))
                .andExpect(jsonPath("$.companies").isEmpty())
                .andExpect(jsonPath("$.classificationId").isNumber());
    }

    @Test
    void embeddingAvailable_retrievesByVector() throws Exception {
        fakeEmbedding.enable("lốp", "thủng", "xăng", "khói", "khoá");
        fakeLlm.respondWith(FakeLlmClient.chat("Ok", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9, true));

        chat("bị thủng lốp rồi").andExpect(status().isOk());

        assertThat(onlyLog().getRetrievalSource()).isEqualTo(RetrievalSource.EMBEDDING);
        assertThat(fakeLlm.lastPrompt().systemInstruction()).contains("Xe máy bị thủng hoặc xịt lốp");
    }

    @Test
    void historyIsSent_lastMessageMustBeFromUser() throws Exception {
        fakeLlm.respondWith(FakeLlmClient.chat("Ok", true, "ENGINE", "MEDIUM", "ONSITE_REPAIR", 0.8, true));
        chat(user.token(), """
                [{"role": "USER", "text": "xe chết máy"}, {"role": "ASSISTANT", "text": "Xe còn nổ không?"},
                 {"role": "USER", "text": "không nổ được"}]
                """).andExpect(status().isOk());
        assertThat(fakeLlm.lastPrompt().turns()).hasSize(3);

        chat(user.token(), "[{\"role\": \"USER\", \"text\": \"xe chết máy\"}, "
                + "{\"role\": \"ASSISTANT\", \"text\": \"Xe còn nổ không?\"}]")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message").value(ValidationMessages.CHAT_LAST_MESSAGE));
    }

    @Test
    void invalidBodies_return400() throws Exception {
        String eleven = "[" + String.join(",", java.util.Collections.nCopies(11,
                "{\"role\": \"USER\", \"text\": \"xe hỏng\"}")) + "]";
        chat(user.token(), eleven).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        chat("a".repeat(501)).andExpect(status().isBadRequest());
        chat(user.token(), "[]").andExpect(status().isBadRequest());
        call(post("/api/assistant/chat"), user.token(),
                "{\"messages\": [{\"role\": \"USER\", \"text\": \"xe hỏng\"}], \"lat\": 21.0, \"lng\": 105.8}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.vehicleType").value(ValidationMessages.VEHICLE_TYPE_REQUIRED));
        assertThat(aiLogRepository.count()).isZero();
    }

    @Test
    void onlyUsersMayChat() throws Exception {
        chat(company.token(), "[{\"role\": \"USER\", \"text\": \"xe hỏng\"}]").andExpect(status().isForbidden());
        chat(null, "[{\"role\": \"USER\", \"text\": \"xe hỏng\"}]").andExpect(status().isUnauthorized());
    }
}
