package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

class LlmResultPostProcessorTest {

    private final LlmResultPostProcessor processor = new LlmResultPostProcessor(JsonMapper.builder().build());
    private final ClassificationInput tireInput =
            new ClassificationInput("Xe bị thủng lốp trước cổng trường", VehicleType.MOTORBIKE);

    private static String json(String category, String urgency, String services, String confidence) {
        return """
                {"category": %s, "urgency": %s, "suggestedServices": %s, "confidence": %s,
                 "explanation": "Mô tả nhắc tới thủng lốp."}
                """.formatted(category, urgency, services, confidence);
    }

    private static String valid() {
        return json("\"TIRE\"", "\"MEDIUM\"", "[\"TIRE_REPAIR\", \"TIRE_REPLACE\"]", "0.82");
    }

    private void assertInvalid(String raw) {
        assertThatThrownBy(() -> processor.process(raw, tireInput))
                .isInstanceOfSatisfying(LlmUnavailableException.class,
                        e -> assertThat(e.reason()).isEqualTo(FallbackReason.INVALID_RESPONSE));
    }

    @Test
    void validJson_isMapped() {
        ClassificationResult result = processor.process(valid(), tireInput);
        assertThat(result.category()).isEqualTo(IncidentCategory.TIRE);
        assertThat(result.urgency()).isEqualTo(Urgency.MEDIUM);
        assertThat(result.suggestedServices()).containsExactly(ServiceCode.TIRE_REPAIR, ServiceCode.TIRE_REPLACE);
        assertThat(result.confidence()).isEqualTo(0.82);
        assertThat(result.explanation()).isEqualTo("Mô tả nhắc tới thủng lốp.");
        assertThat(result.source()).isEqualTo(AiSource.LLM);
        assertThat(result.fallbackReason()).isNull();
    }

    @Test
    void markdownFence_isStripped() {
        ClassificationResult result = processor.process("```json\n" + valid() + "\n```", tireInput);
        assertThat(result.category()).isEqualTo(IncidentCategory.TIRE);
    }

    @Test
    void unknownEnum_isInvalid() {
        assertInvalid(json("\"FLAT_TIRE\"", "\"MEDIUM\"", "[]", "0.8"));
        assertInvalid(json("\"TIRE\"", "\"URGENT\"", "[]", "0.8"));
    }

    @Test
    void confidenceOutOfRange_isInvalid() {
        assertInvalid(json("\"TIRE\"", "\"MEDIUM\"", "[]", "1.5"));
        assertInvalid(json("\"TIRE\"", "\"MEDIUM\"", "[]", "-0.1"));
        assertInvalid(json("\"TIRE\"", "\"MEDIUM\"", "[]", "\"cao\""));
    }

    @Test
    void missingField_isInvalid() {
        assertInvalid("{\"category\": \"TIRE\", \"urgency\": \"MEDIUM\", \"confidence\": 0.8, \"explanation\": \"x\"}");
        assertInvalid("{\"category\": \"TIRE\", \"suggestedServices\": [], \"confidence\": 0.8, \"explanation\": \"x\"}");
        assertInvalid("{\"category\": \"TIRE\", \"urgency\": \"LOW\", \"suggestedServices\": [], \"confidence\": 0.8}");
    }

    @Test
    void notJson_isInvalid() {
        assertInvalid("Xin lỗi, tôi không thể giúp");
        assertInvalid("[1, 2]");
        assertInvalid("");
    }

    @Test
    void emptyServices_fallBackToDefaults() {
        ClassificationResult result = processor.process(json("\"BATTERY\"", "\"MEDIUM\"", "[]", "0.7"), tireInput);
        assertThat(result.suggestedServices()).containsExactly(ServiceCode.JUMP_START, ServiceCode.BATTERY_REPLACE);
    }

    @Test
    void unknownAndDuplicateServices_areFiltered() {
        ClassificationResult result = processor.process(
                json("\"TIRE\"", "\"MEDIUM\"", "[\"TIRE_REPLACE\", \"HELICOPTER\", \"tire_replace\", 5]", "0.7"),
                tireInput);
        assertThat(result.suggestedServices()).containsExactly(ServiceCode.TIRE_REPLACE);
    }

    @Test
    void longExplanation_isTruncated() {
        String raw = "{\"category\": \"TIRE\", \"urgency\": \"MEDIUM\", \"suggestedServices\": [], "
                + "\"confidence\": 0.7, \"explanation\": \"" + "a".repeat(500) + "\"}";
        assertThat(processor.process(raw, tireInput).explanation()).hasSize(LlmResultPostProcessor.MAX_EXPLANATION);
    }

    @Test
    void safetyNet_escalatesToCriticalWhenDescriptionShowsDanger() {
        ClassificationInput danger = new ClassificationInput(
                "Va chạm với ô tô, người ngồi sau bị thương chảy máu", VehicleType.MOTORBIKE);
        ClassificationResult result = processor.process(
                json("\"ACCIDENT\"", "\"HIGH\"", "[\"TOWING\"]", "0.9"), danger);
        assertThat(result.urgency()).isEqualTo(Urgency.CRITICAL);
        assertThat(result.explanation()).endsWith(LlmResultPostProcessor.ESCALATION_NOTE);
    }

    @Test
    void safetyNet_doesNotTouchNormalCases() {
        assertThat(processor.process(valid(), tireInput).urgency()).isEqualTo(Urgency.MEDIUM);
    }
}
