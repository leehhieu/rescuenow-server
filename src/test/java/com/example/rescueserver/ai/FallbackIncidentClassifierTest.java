package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.json.JsonMapper;

/** NFR-05: LLM lỗi kiểu gì thì cũng ra kết quả của luật kèm lý do, không ném lỗi. */
class FallbackIncidentClassifierTest {

    private static final ClassificationInput INPUT =
            new ClassificationInput("Xe bị thủng lốp trước cổng trường", VehicleType.MOTORBIKE);

    private final RuleBasedIncidentClassifier rule = new RuleBasedIncidentClassifier();

    private static IncidentClassifier llmWith(LlmClient client) {
        return new LlmIncidentClassifier(new PromptBuilder(), client,
                new LlmResultPostProcessor(JsonMapper.builder().build()));
    }

    private ClassificationResult classifyWith(LlmClient client) {
        return new FallbackIncidentClassifier(llmWith(client), rule).classify(INPUT);
    }

    private static LlmClient failing(FallbackReason reason) {
        return prompt -> {
            throw new LlmUnavailableException(reason, "giả lập");
        };
    }

    private static void assertRuleResult(ClassificationResult result, FallbackReason reason) {
        assertThat(result.source()).isEqualTo(AiSource.RULE);
        assertThat(result.fallbackReason()).isEqualTo(reason);
        assertThat(result.category()).isEqualTo(IncidentCategory.TIRE);
    }

    @Test
    void timeout_fallsBackToRule() {
        assertRuleResult(classifyWith(failing(FallbackReason.TIMEOUT)), FallbackReason.TIMEOUT);
    }

    @Test
    void quotaExceeded429_fallsBackToRule() {
        assertRuleResult(classifyWith(failing(FallbackReason.HTTP_ERROR)), FallbackReason.HTTP_ERROR);
    }

    @Test
    void malformedJson_fallsBackToRule() {
        assertRuleResult(classifyWith(prompt -> "{\"category\": \"BANANA\"}"), FallbackReason.INVALID_RESPONSE);
    }

    @Test
    void unexpectedRuntimeException_fallsBackToRule() {
        LlmClient broken = prompt -> {
            throw new IllegalStateException("bug");
        };
        assertRuleResult(classifyWith(broken), FallbackReason.UNEXPECTED_ERROR);
    }

    @Test
    void noApiKey_fallsBackImmediately() {
        long start = System.nanoTime();
        ClassificationResult result = classifyWith(new DisabledLlmClient());
        long elapsedMs = (System.nanoTime() - start) / 1_000_000;
        assertRuleResult(result, FallbackReason.LLM_DISABLED);
        assertThat(elapsedMs).isLessThan(500);
    }

    @Test
    void healthyLlm_resultIsUsed() {
        ClassificationResult result = classifyWith(prompt -> """
                {"category":"TIRE","urgency":"MEDIUM","suggestedServices":["TIRE_REPAIR"],
                 "confidence":0.9,"explanation":"Thủng lốp."}
                """);
        assertThat(result.source()).isEqualTo(AiSource.LLM);
        assertThat(result.fallbackReason()).isNull();
        assertThat(result.confidence()).isEqualTo(0.9);
    }

    @Test
    void evenIfFallbackFails_neverThrows() {
        IncidentClassifier brokenRule = input -> {
            throw new IllegalStateException("bug trong luật");
        };
        ClassificationResult result = new FallbackIncidentClassifier(
                llmWith(failing(FallbackReason.TIMEOUT)), brokenRule).classify(INPUT);
        assertThat(result.category()).isEqualTo(IncidentCategory.OTHER);
        assertThat(result.confidence()).isZero();
        assertThat(result.fallbackReason()).isEqualTo(FallbackReason.TIMEOUT);
    }
}
