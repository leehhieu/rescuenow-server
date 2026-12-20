package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.rescueserver.common.domain.IncidentCategory;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class KnowledgeBaseTest {

    private final KnowledgeBase kb = KnowledgeBase.load(KnowledgeBase.DEFAULT_LOCATION);

    @Test
    void realKnowledgeBase_coversEveryCategory_andEveryChunkIsComplete() {
        assertThat(kb.chunks()).hasSizeBetween(25, 40);
        Set<IncidentCategory> covered = kb.chunks().stream().map(KnowledgeChunk::category)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        assertThat(covered).containsAll(Arrays.asList(IncidentCategory.values()));
        assertThat(kb.chunks()).allSatisfy(c -> {
            assertThat(c.title()).isNotBlank();
            assertThat(c.source()).isNotBlank();
            assertThat(c.keywords()).isNotEmpty();
            assertThat(c.text().length()).isBetween(100, 1200);
        });
        assertThat(kb.find("engine-smoke-fire")).isPresent();
    }

    @Test
    void dangerousGuides_tellUsersToCallEmergencyNumbers() {
        for (String id : new String[] {"engine-smoke-fire", "accident-injury", "lockout-keys-inside", "general-railway"}) {
            assertThat(kb.find(id).orElseThrow().text()).as(id).containsAnyOf("113", "114", "115");
        }
        assertThat(kb.find("engine-flooded").orElseThrow().text()).contains("không đề");
        assertThat(kb.find("engine-overheat").orElseThrow().text()).contains("không mở nắp két nước");
    }

    @Test
    void parse_readsFrontMatter_andGeneralCategory() {
        KnowledgeChunk chunk = KnowledgeBase.parse("""
                ---
                id: a
                title: Tiêu đề
                category: GENERAL
                source: Nguồn
                keywords: Thủng Lốp,  hết xăng ,
                ---
                Nội dung.
                """, "a.md");

        assertThat(chunk.category()).isNull();
        assertThat(chunk.keywords()).containsExactly("thủng lốp", "hết xăng");
        assertThat(chunk.text()).isEqualTo("Nội dung.");
    }

    @Test
    void parse_rejectsBrokenFiles() {
        assertThatThrownBy(() -> KnowledgeBase.parse("không có thuộc tính", "x.md")).hasMessageContaining("x.md");
        assertThatThrownBy(() -> KnowledgeBase.parse("---\nid: a\n---\nNội dung", "y.md"))
                .hasMessageContaining("category");
    }
}
