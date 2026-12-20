package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.RetrievalSource;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;
import java.util.List;

/**
 * Strategy truy xuất đoạn hướng dẫn liên quan tới tin nhắn (bước "R" của RAG). Cài đặt:
 * {@link EmbeddingRetriever} (vector), {@link KeywordRetriever} (từ khoá); Decorator {@link FallbackRetriever} thử
 * cái đầu, lỗi hoặc rỗng thì dùng cái sau.
 */
public interface KnowledgeRetriever {

    Retrieval retrieve(Query query);

    /**
     * @param text         nội dung cần tìm (tin nhắn gần nhất của người dùng, đã che dữ liệu cá nhân)
     * @param categoryHint loại sự cố bộ luật đoán được — chỉ để ưu tiên khi khớp từ khoá; có thể {@code null}
     * @param vehicleType  loại xe người dùng chọn — bỏ đoạn chỉ dành cho loại xe khác; {@code null} = không lọc
     */
    record Query(String text, IncidentCategory categoryHint, VehicleType vehicleType, int limit) {
    }

    /** Kết quả: các đoạn theo thứ tự liên quan giảm dần, và cách lấy được chúng. */
    record Retrieval(List<KnowledgeChunk> chunks, RetrievalSource source) {

        public Retrieval {
            chunks = List.copyOf(chunks);
        }

        public static Retrieval none() {
            return new Retrieval(List.of(), RetrievalSource.NONE);
        }
    }
}
