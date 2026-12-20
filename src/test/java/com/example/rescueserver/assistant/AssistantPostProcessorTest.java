package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.assistant.dto.ChatMessageDto;
import com.example.rescueserver.assistant.dto.ChatRole;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import com.example.rescueserver.integration.FakeLlmClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class AssistantPostProcessorTest {

    private final AssistantPostProcessor processor = new AssistantPostProcessor(JsonMapper.builder().build());
    private final List<KnowledgeChunk> retrieved = List.of(
            new KnowledgeChunk("tire-flat-motorbike", "Xe máy thủng lốp", IncidentCategory.TIRE, null, "nguồn", List.of(), "…"));

    private static AssistantInput input(String... userTexts) {
        return new AssistantInput(java.util.Arrays.stream(userTexts)
                .map(t -> new ChatMessageDto(ChatRole.USER, t)).toList(), VehicleType.MOTORBIKE);
    }

    @Test
    void validJson_becomesDecision_withLlmSource() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("1. Tấp vào lề.", true, "TIRE", "MEDIUM",
                "TIRE_REPAIR", 0.9, true, "tire-flat-motorbike"), input("xe máy thủng lốp"), retrieved);

        assertThat(d.reply()).isEqualTo("1. Tấp vào lề.");
        assertThat(d.relevant()).isTrue();
        assertThat(d.category()).isEqualTo(IncidentCategory.TIRE);
        assertThat(d.urgency()).isEqualTo(Urgency.MEDIUM);
        assertThat(d.serviceCode()).isEqualTo(ServiceCode.TIRE_REPAIR);
        assertThat(d.sourceIds()).containsExactly("tire-flat-motorbike");
        assertThat(d.source()).isEqualTo(AiSource.LLM);
        assertThat(d.fallbackReason()).isNull();
    }

    @Test
    void markdownFences_areStripped() {
        String fenced = "```json\n" + FakeLlmClient.chat("Ok", true, "FUEL", "LOW", "FUEL_DELIVERY", 0.8, true) + "```";

        assertThat(processor.process(fenced, input("hết xăng"), retrieved).category()).isEqualTo(IncidentCategory.FUEL);
    }

    @Test
    void dangerSignals_forceCritical_andPrependEmergencyNumbers_whenLlmMissesThem() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("Bạn hãy chờ cứu hộ.", true, "ACCIDENT", "HIGH",
                "TOWING", 0.9, true), input("va chạm xe, có người bị thương chảy máu"), retrieved);

        assertThat(d.urgency()).isEqualTo(Urgency.CRITICAL);
        assertThat(d.emergency()).isTrue();
        assertThat(d.reply()).startsWith(AssistantPostProcessor.EMERGENCY_LINE);
    }

    @Test
    void dangerInEarlierMessage_stillCounts() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("Gọi 114 ngay.", true, "ENGINE", "MEDIUM",
                "TOWING", 0.8, true), input("xe đang bốc cháy ở capo", "giờ phải làm sao"), retrieved);

        assertThat(d.urgency()).isEqualTo(Urgency.CRITICAL);
        assertThat(d.reply()).isEqualTo("Gọi 114 ngay.");
    }

    @Test
    void phoneNumbersInReply_areRemoved_emergencyNumbersKept() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("Gọi công ty ABC số 0912 345 678 hoặc 115.", true,
                "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9, true), input("thủng lốp"), retrieved);

        assertThat(d.reply()).doesNotContain("0912").contains("115").contains(PiiMasker.HIDDEN);
    }

    @Test
    void inventedSourceIds_areDropped() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("Ok", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9,
                true, "tire-flat-motorbike", "khong-ton-tai"), input("thủng lốp"), retrieved);

        assertThat(d.sourceIds()).containsExactly("tire-flat-motorbike");
    }

    @Test
    void offTopic_isForcedToOther_withZeroConfidence() {
        AssistantDecision d = processor.process(FakeLlmClient.chat("Mình chỉ hỗ trợ sự cố xe.", false, "TIRE", "HIGH",
                "TIRE_REPAIR", 0.7, true), input("thời tiết hôm nay thế nào"), retrieved);

        assertThat(d.relevant()).isFalse();
        assertThat(d.category()).isEqualTo(IncidentCategory.OTHER);
        assertThat(d.confidence()).isZero();
        assertThat(d.needsRescue()).isFalse();
        assertThat(d.actions(0.6)).isEmpty();
    }

    @Test
    void longReply_isTruncated() {
        String reply = "a".repeat(AssistantPostProcessor.MAX_REPLY + 200);
        AssistantDecision d = processor.process(FakeLlmClient.chat(reply, true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9,
                true), input("thủng lốp"), retrieved);

        assertThat(d.reply()).hasSize(AssistantPostProcessor.MAX_REPLY);
    }

    @Test
    void invalidOutputs_areRejectedAsInvalidResponse() {
        for (String raw : List.of("không phải json", "[]", "{\"reply\": \"x\"}",
                FakeLlmClient.chat("x", true, "FLAT", "MEDIUM", "TIRE_REPAIR", 0.9, true),
                FakeLlmClient.chat("x", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 1.5, true),
                FakeLlmClient.chat("", true, "TIRE", "MEDIUM", "TIRE_REPAIR", 0.9, true))) {
            assertThatThrownBy(() -> processor.process(raw, input("thủng lốp"), retrieved))
                    .as(raw)
                    .isInstanceOfSatisfying(LlmUnavailableException.class,
                            e -> assertThat(e.reason()).isEqualTo(FallbackReason.INVALID_RESPONSE));
        }
    }

    @Test
    void companyHint_isRemovedWhenNoCardsShown_keepingTheRestOfTheSentence() {
        String reply = "Bạn mô tả rõ hơn được không? Hướng dẫn chỉ mang tính tham khảo, bạn có thể chọn đội cứu hộ "
                + "trong danh sách bên dưới. Bạn đã ở nơi an toàn chưa?";

        assertThat(AssistantPostProcessor.alignCompanyHint(reply, false, false))
                .isEqualTo("Bạn mô tả rõ hơn được không? Hướng dẫn chỉ mang tính tham khảo. Bạn đã ở nơi an toàn chưa?");
        assertThat(AssistantPostProcessor.alignCompanyHint(reply, true, true)).isEqualTo(reply);
        assertThat(AssistantPostProcessor.alignCompanyHint("1. Dắt xe vào lề.\nBạn có thể chọn đội cứu hộ trong danh "
                + "sách bên dưới.", true, false))
                .isEqualTo("1. Dắt xe vào lề.\n\n" + AssistantPostProcessor.NO_COMPANY);
    }

    @Test
    void inlineNumberedSteps_areBrokenIntoLines_butNotNumbers() {
        assertThat(AssistantPostProcessor.breakNumberedSteps(
                "Bạn làm như sau: 1. Giảm ga. 2. Tấp vào lề. Giá khoảng 1.500 đồng, cách 2,5 km."))
                .isEqualTo("Bạn làm như sau:\n1. Giảm ga.\n2. Tấp vào lề. Giá khoảng 1.500 đồng, cách 2,5 km.");
        assertThat(AssistantPostProcessor.breakNumberedSteps("1. A\n2. B")).isEqualTo("1. A\n2. B");
    }
}
