package com.example.rescueserver.assistant;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;
import java.util.List;

/**
 * Một đoạn trong kho hướng dẫn an toàn ({@code resources/knowledge/*.md}).
 *
 * @param category loại sự cố đoạn này nói tới; {@code null} = hướng dẫn chung (đặt cảnh báo, số khẩn cấp…)
 * @param vehicle  đoạn chỉ dành cho loại xe này; {@code null} = mọi loại xe
 * @param source   nguồn tham khảo công khai mà nội dung dựa vào
 * @param keywords cụm từ khoá còn dấu, đã chuẩn hoá ({@code TextNormalizer.accented}) cho bộ truy xuất dự phòng
 */
public record KnowledgeChunk(String id, String title, IncidentCategory category, VehicleType vehicle, String source,
                             List<String> keywords, String text) {

    public KnowledgeChunk {
        keywords = List.copyOf(keywords);
    }

    /** Đoạn có dùng được cho loại xe này không ({@code vehicleType} null = không lọc). */
    public boolean appliesTo(VehicleType vehicleType) {
        return vehicle == null || vehicleType == null || vehicle == vehicleType;
    }

    /** Văn bản đưa cho model embedding theo định dạng tài liệu của Gemini ({@code title: … | text: …}). */
    public String embeddingText() {
        return "title: " + title + " | text: " + text;
    }
}
