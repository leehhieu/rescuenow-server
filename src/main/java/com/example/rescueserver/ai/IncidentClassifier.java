package com.example.rescueserver.ai;

/**
 * Strategy phân loại sự cố từ mô tả. Các cài đặt: {@link RuleBasedIncidentClassifier} (luật từ khoá),
 * {@link LlmIncidentClassifier} (LLM qua Adapter {@link LlmClient}); các Decorator
 * {@link FallbackIncidentClassifier} và {@link CachingIncidentClassifier} bọc thêm hành vi mà không sửa lớp bên trong.
 */
public interface IncidentClassifier {

    ClassificationResult classify(ClassificationInput input);
}
