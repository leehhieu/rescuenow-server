package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class AiPropertiesTest {

    @Test
    void noKey_meansDegradedModeWithDefaults() {
        AiProperties props = new AiProperties(null, "", "", null, null, null, null, null, null, null);
        assertThat(props.llmEnabled()).isFalse();
        assertThat(props.timeout()).isEqualTo(Duration.ofSeconds(5));
        assertThat(props.cacheTtl()).isEqualTo(Duration.ofHours(24));
        assertThat(props.lowConfidenceThreshold()).isEqualTo(0.6);
    }

    @Test
    void keyWithoutModel_stopsStartupWithClearMessage() {
        assertThatThrownBy(() -> new AiProperties("gemini", "abc", " ", null, null, null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AI_MODEL");
    }

    @Test
    void unsupportedProvider_withKey_isRejected() {
        assertThatThrownBy(() -> new AiProperties("openai", "abc", "gpt", null, null, null, null, null, null, null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("AI_PROVIDER");
    }
}
