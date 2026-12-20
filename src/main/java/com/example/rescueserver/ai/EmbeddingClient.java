package com.example.rescueserver.ai;

import java.util.List;

/**
 * Adapter tới dịch vụ embedding: mỗi văn bản → một vector đã chuẩn hoá L2 (độ dài 1, nên cosine = tích vô hướng).
 * Lỗi gì cũng ném {@link LlmUnavailableException} kèm {@link FallbackReason}, giống {@link LlmClient}.
 */
public interface EmbeddingClient {

    /** Trả vector theo đúng thứ tự {@code texts}. */
    List<float[]> embed(List<String> texts);

    /** Chuẩn hoá L2; vector toàn 0 giữ nguyên. */
    static float[] normalize(float[] vector) {
        double sum = 0;
        for (float v : vector) {
            sum += (double) v * v;
        }
        if (sum == 0) {
            return vector;
        }
        double norm = Math.sqrt(sum);
        float[] out = new float[vector.length];
        for (int i = 0; i < vector.length; i++) {
            out[i] = (float) (vector[i] / norm);
        }
        return out;
    }
}
