package com.example.rescueserver.ai;

/** Phân loại bằng LLM: {@link PromptBuilder} → {@link LlmClient} → {@link LlmResultPostProcessor}. */
public class LlmIncidentClassifier implements IncidentClassifier {

    private final PromptBuilder promptBuilder;
    private final LlmClient llmClient;
    private final LlmResultPostProcessor postProcessor;

    public LlmIncidentClassifier(PromptBuilder promptBuilder, LlmClient llmClient,
                                 LlmResultPostProcessor postProcessor) {
        this.promptBuilder = promptBuilder;
        this.llmClient = llmClient;
        this.postProcessor = postProcessor;
    }

    @Override
    public ClassificationResult classify(ClassificationInput input) {
        String raw = llmClient.complete(promptBuilder.build(input));
        return postProcessor.process(raw, input);
    }
}
