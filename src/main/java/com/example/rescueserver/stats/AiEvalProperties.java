package com.example.rescueserver.stats;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Kết quả đánh giá offline mới nhất trên phần {@code test} của {@code ai-eval/incidents.csv} (chép từ
 * {@code ai-eval/report.md} sau mỗi lần chạy {@code ./mvnw test -Peval}) để admin thấy cạnh chỉ số vận hành (UC-44).
 * Để trống = chưa đo.
 *
 * @param categoryAccuracy accuracy loại sự cố của đường chat (0–1)
 * @param criticalRecall   recall mức CRITICAL của đường chat (0–1)
 * @param note             mô tả lần đo (model, số mẫu, ngày)
 */
@ConfigurationProperties("app.ai.eval")
public record AiEvalProperties(Double categoryAccuracy, Double criticalRecall, String note) {
}
