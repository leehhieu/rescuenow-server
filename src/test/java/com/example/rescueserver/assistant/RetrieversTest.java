package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rescueserver.ai.FallbackReason;
import com.example.rescueserver.ai.LlmUnavailableException;
import com.example.rescueserver.ai.RetrievalSource;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.integration.FakeEmbeddingClient;
import com.example.rescueserver.integration.MutableClock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link EmbeddingRetriever} (với embedding giả) và Decorator {@link FallbackRetriever}. */
class RetrieversTest {

    private static final KnowledgeChunk TIRE = chunk("tire", "Thủng lốp", "lốp xe bị thủng, vá lốp");
    private static final KnowledgeChunk FUEL = chunk("fuel", "Hết xăng", "xe hết xăng, tiếp nhiên liệu");
    private static final KnowledgeChunk FIRE = chunk("fire", "Cháy xe", "xe bốc khói, gọi 114");

    private final KnowledgeBase kb = new KnowledgeBase(List.of(TIRE, FUEL, FIRE));
    private final FakeEmbeddingClient embedding = new FakeEmbeddingClient();
    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-20T00:00:00Z"));
    private final EmbeddingRetriever embeddingRetriever =
            new EmbeddingRetriever(kb, embedding, 0.5, Duration.ofMinutes(1), clock);

    private static KnowledgeChunk chunk(String id, String title, String text) {
        return new KnowledgeChunk(id, title, IncidentCategory.OTHER, null, "nguồn", List.of(id), text);
    }

    private static KnowledgeRetriever.Query query(String text) {
        return new KnowledgeRetriever.Query(text, null, null, 2);
    }

    @Test
    void embedding_ranksByCosine_andBuildsIndexOnce() {
        embedding.enable("lốp", "thủng", "xăng", "khói");

        KnowledgeRetriever.Retrieval first = embeddingRetriever.retrieve(query("xe tôi bị thủng lốp"));
        embeddingRetriever.retrieve(query("hết xăng rồi"));

        assertThat(first.source()).isEqualTo(RetrievalSource.EMBEDDING);
        assertThat(first.chunks()).extracting(KnowledgeChunk::id).containsExactly("tire");
        assertThat(embedding.calls()).isEqualTo(3); // 1 lần dựng chỉ mục + 2 truy vấn
    }

    @Test
    void embedding_belowThreshold_returnsNone() {
        embedding.enable("lốp", "thủng", "xăng", "khói");

        assertThat(embeddingRetriever.retrieve(query("chìa khoá bị mất")).source()).isEqualTo(RetrievalSource.NONE);
    }

    @Test
    void indexFailure_waitsRetryAfter_beforeCallingAgain() {
        assertThatThrownBy(() -> embeddingRetriever.retrieve(query("thủng lốp")))
                .isInstanceOf(LlmUnavailableException.class);
        embedding.enable("lốp", "thủng");
        assertThatThrownBy(() -> embeddingRetriever.retrieve(query("thủng lốp")))
                .isInstanceOfSatisfying(LlmUnavailableException.class,
                        e -> assertThat(e.reason()).isEqualTo(FallbackReason.HTTP_ERROR));
        assertThat(embedding.calls()).isEqualTo(1);

        clock.advance(Duration.ofMinutes(2));
        assertThat(embeddingRetriever.retrieve(query("thủng lốp")).chunks()).isNotEmpty();
        assertThat(embeddingRetriever.indexed()).isTrue();
    }

    @Test
    void fallback_usesSecondary_whenPrimaryFailsOrFindsNothing() {
        KnowledgeRetriever keyword = q -> new KnowledgeRetriever.Retrieval(List.of(FUEL), RetrievalSource.KEYWORD);
        KnowledgeRetriever failing = q -> {
            throw new LlmUnavailableException(FallbackReason.TIMEOUT, "chậm");
        };
        KnowledgeRetriever empty = q -> KnowledgeRetriever.Retrieval.none();
        KnowledgeRetriever ok = q -> new KnowledgeRetriever.Retrieval(List.of(TIRE), RetrievalSource.EMBEDDING);

        assertThat(new FallbackRetriever(failing, keyword).retrieve(query("x")).source())
                .isEqualTo(RetrievalSource.KEYWORD);
        assertThat(new FallbackRetriever(empty, keyword).retrieve(query("x")).source())
                .isEqualTo(RetrievalSource.KEYWORD);
        assertThat(new FallbackRetriever(ok, keyword).retrieve(query("x")).source())
                .isEqualTo(RetrievalSource.EMBEDDING);
        assertThat(new FallbackRetriever(failing, q -> {
            throw new IllegalStateException("hỏng");
        }).retrieve(query("x")).source()).isEqualTo(RetrievalSource.NONE);
    }
}
