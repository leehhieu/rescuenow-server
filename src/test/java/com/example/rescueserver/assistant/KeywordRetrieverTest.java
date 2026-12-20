package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.ai.RetrievalSource;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;
import org.junit.jupiter.api.Test;

class KeywordRetrieverTest {

    private final KeywordRetriever retriever = new KeywordRetriever(KnowledgeBase.load(KnowledgeBase.DEFAULT_LOCATION));

    private KnowledgeRetriever.Retrieval find(String text, IncidentCategory hint) {
        return retriever.retrieve(new KnowledgeRetriever.Query(text, hint, VehicleType.MOTORBIKE, 3));
    }

    @Test
    void accentedMessage_findsMatchingGuideFirst() {
        KnowledgeRetriever.Retrieval r = find("xe máy bị thủng lốp giữa đường", IncidentCategory.TIRE);

        assertThat(r.source()).isEqualTo(RetrievalSource.KEYWORD);
        assertThat(r.chunks().getFirst().id()).isEqualTo("tire-flat-motorbike");
    }

    @Test
    void unaccentedMessage_isMatchedWithoutDiacritics() {
        assertThat(find("xe may het xang roi", IncidentCategory.FUEL).chunks().getFirst().id())
                .isEqualTo("fuel-empty-motorbike");
    }

    @Test
    void accentedRunning_doesNotMatchFire() {
        assertThat(find("đang chạy trên đường thì xe tự tắt máy", IncidentCategory.ENGINE).chunks())
                .extracting(KnowledgeChunk::id).doesNotContain("engine-smoke-fire").contains("engine-stall");
    }

    @Test
    void singleKeyword_findsGeneralGuide() {
        assertThat(find("cao tốc", IncidentCategory.TIRE).chunks().getFirst().id())
                .isEqualTo("general-highway-breakdown");
    }

    @Test
    void noMatch_returnsNone_andLimitIsRespected() {
        assertThat(find("hôm nay trời đẹp", null).source()).isEqualTo(RetrievalSource.NONE);
        assertThat(find("tai nạn va chạm có người bị thương chảy máu trên cao tốc ban đêm", null).chunks())
                .hasSizeLessThanOrEqualTo(3);
    }

    @Test
    void guidesForTheOtherVehicleType_areSkipped() {
        KnowledgeRetriever.Retrieval car = retriever.retrieve(
                new KnowledgeRetriever.Query("xe bị thủng lốp, lốp xẹp", IncidentCategory.TIRE, VehicleType.CAR, 3));
        KnowledgeRetriever.Retrieval bike = find("xe bị thủng lốp, lốp xẹp", IncidentCategory.TIRE);

        assertThat(car.chunks()).extracting(KnowledgeChunk::id).contains("tire-flat-car")
                .doesNotContain("tire-flat-motorbike");
        assertThat(bike.chunks()).extracting(KnowledgeChunk::id).contains("tire-flat-motorbike")
                .doesNotContain("tire-flat-car");
    }
}
