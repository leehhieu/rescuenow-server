package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.ai.AiSource;
import com.example.rescueserver.assistant.dto.AssistantAction;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Luật suy ra hành động của trợ lý (BR-09 nguy hiểm → số khẩn cấp, BR-10 độ tin cậy thấp → không gợi ý dịch vụ). */
class AssistantDecisionTest {

    private static AssistantDecision decision(boolean relevant, Urgency urgency, double confidence, boolean rescue) {
        return new AssistantDecision("r", relevant, IncidentCategory.TIRE, urgency, ServiceCode.TIRE_REPAIR,
                confidence, rescue, List.of(), AiSource.LLM, null);
    }

    @Test
    void confidentRescueNeed_showsCompanies() {
        assertThat(decision(true, Urgency.MEDIUM, 0.8, true).actions(0.6))
                .containsExactly(AssistantAction.SHOW_COMPANIES);
    }

    @Test
    void lowConfidence_asksMore_insteadOfShowingCompanies_BR10() {
        assertThat(decision(true, Urgency.MEDIUM, 0.59, true).actions(0.6)).containsExactly(AssistantAction.ASK_MORE);
    }

    @Test
    void critical_alwaysCallsEmergencyFirst() {
        assertThat(decision(true, Urgency.CRITICAL, 0.9, true).actions(0.6))
                .containsExactly(AssistantAction.CALL_EMERGENCY, AssistantAction.SHOW_COMPANIES);
        assertThat(decision(true, Urgency.CRITICAL, 0.3, true).actions(0.6))
                .containsExactly(AssistantAction.CALL_EMERGENCY, AssistantAction.ASK_MORE);
    }

    @Test
    void noRescueNeeded_orOffTopic_showsNothing() {
        assertThat(decision(true, Urgency.LOW, 0.9, false).actions(0.6)).isEmpty();
        assertThat(decision(false, Urgency.MEDIUM, 0, false).actions(0.6)).isEmpty();
    }
}
