package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.EmbeddingClient;
import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.ai.RetrievalSource;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Truy xuất bằng embedding: vector của mọi đoạn tính <b>một lần</b> (lười, ở lần gọi đầu hoặc lúc khởi động) và giữ
 * trong bộ nhớ — kho chỉ vài chục đoạn nên không cần vector DB. Mỗi lượt chat embed tin nhắn (tiền tố truy vấn của
 * Gemini), lấy top-k theo cosine ≥ {@code minSimilarity}. Dựng chỉ mục lỗi thì chờ {@code retryAfter} mới thử lại;
 * trong lúc chờ ném {@link LlmUnavailableException} ngay để {@link FallbackRetriever} chuyển sang từ khoá.
 */
public class EmbeddingRetriever implements KnowledgeRetriever {

    static final String QUERY_PREFIX = "task: search result | query: ";

    private final KnowledgeBase knowledgeBase;
    private final EmbeddingClient embeddingClient;
    private final double minSimilarity;
    private final Duration retryAfter;
    private final Clock clock;

    private volatile List<float[]> index;
    private volatile Instant lastFailure;

    public EmbeddingRetriever(KnowledgeBase knowledgeBase, EmbeddingClient embeddingClient, double minSimilarity,
                              Duration retryAfter, Clock clock) {
        this.knowledgeBase = knowledgeBase;
        this.embeddingClient = embeddingClient;
        this.minSimilarity = minSimilarity;
        this.retryAfter = retryAfter;
        this.clock = clock;
    }

    @Override
    public Retrieval retrieve(Query query) {
        List<float[]> vectors = ensureIndex();
        float[] q = embeddingClient.embed(List.of(QUERY_PREFIX + query.text())).getFirst();
        List<KnowledgeChunk> chunks = knowledgeBase.chunks();
        record Scored(KnowledgeChunk chunk, double similarity) {
        }
        List<Scored> scored = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            if (!chunks.get(i).appliesTo(query.vehicleType())) {
                continue;
            }
            double similarity = dot(q, vectors.get(i));
            if (similarity >= minSimilarity) {
                scored.add(new Scored(chunks.get(i), similarity));
            }
        }
        List<KnowledgeChunk> top = scored.stream()
                .sorted(Comparator.comparingDouble(Scored::similarity).reversed())
                .limit(query.limit())
                .map(Scored::chunk)
                .toList();
        return top.isEmpty() ? Retrieval.none() : new Retrieval(top, RetrievalSource.EMBEDDING);
    }

    /** Dựng chỉ mục sẵn (gọi lúc khởi động); lỗi thì nuốt — lần chat sau sẽ thử lại hoặc dùng từ khoá. */
    public boolean warmUp() {
        try {
            ensureIndex();
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    public boolean indexed() {
        return index != null;
    }

    private List<float[]> ensureIndex() {
        List<float[]> current = index;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (index != null) {
                return index;
            }
            Instant failedAt = lastFailure;
            if (failedAt != null && clock.instant().isBefore(failedAt.plus(retryAfter))) {
                throw new LlmUnavailableException(FallbackReason.HTTP_ERROR,
                        "Chỉ mục embedding chưa dựng được, thử lại sau " + failedAt.plus(retryAfter));
            }
            try {
                List<float[]> vectors = embeddingClient.embed(
                        knowledgeBase.chunks().stream().map(KnowledgeChunk::embeddingText).toList());
                if (vectors.size() != knowledgeBase.chunks().size()) {
                    throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Số vector không khớp số đoạn");
                }
                index = List.copyOf(vectors);
                lastFailure = null;
                return index;
            } catch (RuntimeException e) {
                lastFailure = clock.instant();
                throw e;
            }
        }
    }

    static double dot(float[] a, float[] b) {
        if (a.length != b.length) {
            throw new LlmUnavailableException(FallbackReason.INVALID_RESPONSE, "Số chiều vector không khớp");
        }
        double sum = 0;
        for (int i = 0; i < a.length; i++) {
            sum += (double) a[i] * b[i];
        }
        return sum;
    }
}
