package com.example.rescueserver.ai;

import java.net.http.HttpClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import tools.jackson.databind.ObjectMapper;

/**
 * Lắp ráp bộ phân loại: {@code Caching( Fallback( Llm, Rule ) )}. Không có API key thì LLM là
 * {@link DisabledLlmClient} — chuỗi vẫn như cũ, Fallback chuyển ngay sang luật với lý do {@code LLM_DISABLED}.
 */
@Configuration
public class AiConfig {

    @Bean
    public RuleBasedIncidentClassifier ruleBasedIncidentClassifier() {
        return new RuleBasedIncidentClassifier();
    }

    /**
     * Boot 4 chỉ tạo bean {@code RestClient.Builder} khi có starter {@code restclient}; ở đây chỉ một client nên dựng
     * trực tiếp bằng {@link RestClient#builder()}.
     */
    @Bean
    public LlmClient llmClient(AiProperties properties, ObjectMapper objectMapper) {
        if (!properties.llmEnabled()) {
            return new DisabledLlmClient();
        }
        return new GeminiLlmClient(RestClient.builder().requestFactory(requestFactory(properties)),
                objectMapper, properties.baseUrl(), properties.apiKey(), properties.model(),
                properties.thinkingLevel());
    }

    @Bean
    @Primary
    public IncidentClassifier incidentClassifier(AiProperties properties, LlmClient llmClient,
                                                 RuleBasedIncidentClassifier ruleBased, ObjectMapper objectMapper) {
        IncidentClassifier llm = new LlmIncidentClassifier(new PromptBuilder(), llmClient,
                new LlmResultPostProcessor(objectMapper));
        return new CachingIncidentClassifier(new FallbackIncidentClassifier(llm, ruleBased),
                properties.cacheTtl(), properties.cacheMaxSize());
    }

    /** Timeout kết nối 2 s, đọc {@code app.ai.timeout} (5 s) — NFR-06: phân loại &lt; 6 s kể cả khi LLM treo. */
    public static JdkClientHttpRequestFactory requestFactory(AiProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(properties.timeout());
        return factory;
    }
}
