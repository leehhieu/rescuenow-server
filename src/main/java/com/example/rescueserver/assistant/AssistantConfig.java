package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.AiConfig;
import com.example.rescueserver.ai.AiProperties;
import com.example.rescueserver.ai.DisabledEmbeddingClient;
import com.example.rescueserver.ai.EmbeddingClient;
import com.example.rescueserver.ai.GeminiEmbeddingClient;
import com.example.rescueserver.ai.LlmClient;
import com.example.rescueserver.ai.RuleBasedIncidentClassifier;
import java.time.Clock;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.event.EventListener;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

/**
 * Lắp ráp trợ lý AI: kho kiến thức, truy xuất {@code Fallback( Embedding, Keyword )}, prompt, hậu xử lý, chế độ cơ
 * bản. Không có API key thì embedding là {@link DisabledEmbeddingClient} → truy xuất bằng từ khoá ngay.
 */
@Configuration
public class AssistantConfig {

    @Bean
    public KnowledgeBase knowledgeBase() {
        return KnowledgeBase.load(KnowledgeBase.DEFAULT_LOCATION);
    }

    @Bean
    public EmbeddingClient embeddingClient(AiProperties ai, AssistantProperties assistant, ObjectMapper objectMapper) {
        if (!ai.llmEnabled()) {
            return new DisabledEmbeddingClient();
        }
        return new GeminiEmbeddingClient(RestClient.builder().requestFactory(AiConfig.requestFactory(ai)),
                objectMapper, ai.baseUrl(), ai.apiKey(), assistant.embeddingModel(), assistant.embeddingDimensions());
    }

    @Bean
    public EmbeddingRetriever embeddingRetriever(KnowledgeBase knowledgeBase, EmbeddingClient embeddingClient,
                                                 AssistantProperties properties, Clock clock) {
        return new EmbeddingRetriever(knowledgeBase, embeddingClient, properties.minSimilarity(),
                properties.indexRetryAfter(), clock);
    }

    /** {@code @Primary}: bean {@link EmbeddingRetriever} cũng là một {@link KnowledgeRetriever}. */
    @Bean
    @Primary
    public KnowledgeRetriever knowledgeRetriever(EmbeddingRetriever embeddingRetriever, KnowledgeBase knowledgeBase) {
        return new FallbackRetriever(embeddingRetriever, new KeywordRetriever(knowledgeBase));
    }

    @Bean
    public FallbackAssistant fallbackAssistant(RuleBasedIncidentClassifier ruleClassifier, AiProperties ai) {
        return new FallbackAssistant(ruleClassifier, ai.lowConfidenceThreshold());
    }

    @Bean
    public AssistantEngine assistantEngine(KnowledgeRetriever retriever, FallbackAssistant fallbackAssistant,
                                           RuleBasedIncidentClassifier ruleClassifier, LlmClient llmClient,
                                           ObjectMapper objectMapper, AssistantProperties properties) {
        return new AssistantEngine(retriever, new AssistantPromptBuilder(), new AssistantPostProcessor(objectMapper),
                fallbackAssistant, ruleClassifier, llmClient, properties.topK());
    }

    /** Dựng chỉ mục embedding ở luồng nền sau khi khởi động để lượt chat đầu không phải chờ; lỗi thì bỏ qua. */
    @EventListener(ApplicationReadyEvent.class)
    public void warmUpIndex(ApplicationReadyEvent event) {
        EmbeddingRetriever retriever = event.getApplicationContext().getBean(EmbeddingRetriever.class);
        Thread.ofVirtual().name("assistant-index-warmup").start(retriever::warmUp);
    }
}
