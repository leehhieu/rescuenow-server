package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import com.example.rescueserver.assistant.dto.AssistantAction;
import com.example.rescueserver.assistant.dto.ChatMessageDto;
import com.example.rescueserver.assistant.dto.ChatRole;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Chế độ cơ bản (fallback bắt buộc theo đề): luật từ khoá + câu mẫu, không cần LLM. */
class FallbackAssistantTest {

    private final FallbackAssistant fallback = new FallbackAssistant(new RuleBasedIncidentClassifier(), 0.6);
    private final KnowledgeBase kb = KnowledgeBase.load(KnowledgeBase.DEFAULT_LOCATION);
    private final KeywordRetriever retriever = new KeywordRetriever(kb);

    private AssistantDecision reply(String text, FallbackReason reason) {
        AssistantInput input = new AssistantInput(List.of(new ChatMessageDto(ChatRole.USER, text)), VehicleType.MOTORBIKE);
        List<KnowledgeChunk> chunks = retriever.retrieve(new KnowledgeRetriever.Query(text, null, VehicleType.MOTORBIKE, 3)).chunks();
        return fallback.reply(input, chunks, reason);
    }

    @Test
    void clearIncident_isClassifiedByRules_withGuideAndCompanies() {
        AssistantDecision d = reply("xe máy bị thủng lốp, cán phải đinh, lốp xẹp hẳn", FallbackReason.TIMEOUT);

        assertThat(d.source()).isEqualTo(AiSource.RULE);
        assertThat(d.fallbackReason()).isEqualTo(FallbackReason.TIMEOUT);
        assertThat(d.category()).isEqualTo(IncidentCategory.TIRE);
        assertThat(d.reply()).startsWith(FallbackAssistant.BASIC_MODE).contains("Xe máy bị thủng hoặc xịt lốp")
                .contains(FallbackAssistant.CHOOSE_COMPANY);
        assertThat(d.sourceIds()).containsExactly("tire-flat-motorbike");
        assertThat(d.actions(0.6)).containsExactly(AssistantAction.SHOW_COMPANIES);
    }

    @Test
    void danger_isCritical_withEmergencyLine() {
        AssistantDecision d = reply("xe đang bốc cháy, khói đen mù mịt", FallbackReason.HTTP_ERROR);

        assertThat(d.urgency()).isEqualTo(Urgency.CRITICAL);
        assertThat(d.reply()).contains(AssistantPostProcessor.EMERGENCY_LINE);
        assertThat(d.actions(0.6)).contains(AssistantAction.CALL_EMERGENCY);
    }

    @Test
    void danger_picksGuideMatchingTheMessage_notTheClosestVector() {
        // Thứ tự embedding thật khi LLM lỗi: đoạn "không ai bị thương" đứng trước (lỗi #27)
        for (String text : List.of("Va chạm, có người bị thương", "va cham, co nguoi bi thuong")) {
            AssistantDecision d = replyWith(text, "accident-minor", "accident-injury", "general-emergency-numbers");

            assertThat(d.urgency()).isEqualTo(Urgency.CRITICAL);
            assertThat(d.sourceIds()).containsExactly("accident-injury");
            assertThat(d.reply()).contains("Tai nạn có người bị thương:").doesNotContain("Va chạm nhẹ, không ai bị thương");
        }
    }

    @Test
    void noDanger_keepsRetrievalOrder() {
        // "bánh xe hết hơi" không trùng từ khoá nào: vẫn dùng đoạn gần nghĩa nhất do embedding tìm ra
        AssistantDecision d = replyWith("bánh xe hết hơi", "tire-flat-motorbike", "general-waiting-rescue");

        assertThat(d.urgency()).isNotEqualTo(Urgency.CRITICAL);
        assertThat(d.sourceIds()).containsExactly("tire-flat-motorbike");
    }

    /** Trả lời với các đoạn theo đúng thứ tự cho trước (giả lập truy xuất embedding). */
    private AssistantDecision replyWith(String text, String... chunkIds) {
        List<KnowledgeChunk> chunks = Stream.of(chunkIds)
                .map(id -> kb.chunks().stream().filter(c -> c.id().equals(id)).findFirst().orElseThrow()).toList();
        return fallback.reply(new AssistantInput(List.of(new ChatMessageDto(ChatRole.USER, text)), VehicleType.MOTORBIKE),
                chunks, FallbackReason.HTTP_ERROR);
    }

    @Test
    void offTopic_getsPoliteRedirect_andNoActions() {
        AssistantDecision d = reply("hôm nay ăn gì cho ngon nhỉ", FallbackReason.LLM_DISABLED);

        assertThat(d.relevant()).isFalse();
        assertThat(d.category()).isEqualTo(IncidentCategory.OTHER);
        assertThat(d.reply()).contains(FallbackAssistant.OFF_TOPIC);
        assertThat(d.actions(0.6)).isEmpty();
    }

    @Test
    void vagueDescription_asksMore() {
        AssistantDecision d = reply("xe bị sao ấy, đi được một đoạn rồi kêu lạ, đẩy xe", FallbackReason.TIMEOUT);

        assertThat(d.relevant()).isTrue();
        if (d.confidence() < 0.6) {
            assertThat(d.reply()).contains(FallbackAssistant.ASK_MORE);
            assertThat(d.actions(0.6)).containsExactly(AssistantAction.ASK_MORE);
        }
    }
}
