package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.VehicleType;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

/**
 * Kho hướng dẫn an toàn nạp một lần lúc khởi động từ {@code classpath:knowledge/*.md}. Mỗi file một đoạn, đầu file
 * là khối thuộc tính giữa hai dòng {@code ---}: {@code id}, {@code title}, {@code category} (mã loại sự cố hoặc
 * {@code GENERAL}), {@code vehicle} (tuỳ chọn: {@code MOTORBIKE} / {@code CAR}), {@code source}, {@code keywords}
 * (phân cách bằng dấu phẩy). Sửa kiến thức = sửa file, không cần
 * đổi code (ưu điểm của RAG).
 */
public class KnowledgeBase {

    public static final String DEFAULT_LOCATION = "classpath:knowledge/*.md";

    private final List<KnowledgeChunk> chunks;
    private final Map<String, KnowledgeChunk> byId;

    public KnowledgeBase(List<KnowledgeChunk> chunks) {
        this.chunks = List.copyOf(chunks);
        Map<String, KnowledgeChunk> map = new LinkedHashMap<>();
        for (KnowledgeChunk chunk : this.chunks) {
            if (map.put(chunk.id(), chunk) != null) {
                throw new IllegalStateException("Trùng id đoạn kiến thức: " + chunk.id());
            }
        }
        this.byId = map;
    }

    public static KnowledgeBase load(String location) {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver().getResources(location);
            List<KnowledgeChunk> chunks = new ArrayList<>();
            Arrays.stream(resources).sorted(Comparator.comparing(r -> String.valueOf(r.getFilename())))
                    .forEach(r -> chunks.add(parse(read(r), String.valueOf(r.getFilename()))));
            return new KnowledgeBase(chunks);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được kho kiến thức " + location, e);
        }
    }

    public List<KnowledgeChunk> chunks() {
        return chunks;
    }

    public Optional<KnowledgeChunk> find(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    static KnowledgeChunk parse(String content, String fileName) {
        String text = content.replace("\r\n", "\n").strip();
        if (!text.startsWith("---")) {
            throw new IllegalStateException(fileName + ": thiếu khối thuộc tính '---'");
        }
        int end = text.indexOf("\n---", 3);
        if (end < 0) {
            throw new IllegalStateException(fileName + ": khối thuộc tính chưa đóng bằng '---'");
        }
        Map<String, String> meta = new HashMap<>();
        for (String line : text.substring(3, end).split("\n")) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                meta.put(line.substring(0, colon).trim().toLowerCase(Locale.ROOT), line.substring(colon + 1).trim());
            }
        }
        String body = text.substring(end + 4).strip();
        String id = required(meta, "id", fileName);
        String category = required(meta, "category", fileName);
        List<String> keywords = Arrays.stream(meta.getOrDefault("keywords", "").split(","))
                .map(TextNormalizer::accented).filter(k -> !k.isBlank()).distinct().toList();
        if (body.isBlank()) {
            throw new IllegalStateException(fileName + ": nội dung trống");
        }
        String vehicle = meta.get("vehicle");
        return new KnowledgeChunk(id, required(meta, "title", fileName),
                "GENERAL".equalsIgnoreCase(category) ? null : IncidentCategory.valueOf(category.toUpperCase(Locale.ROOT)),
                vehicle == null || vehicle.isBlank() ? null : VehicleType.valueOf(vehicle.toUpperCase(Locale.ROOT)),
                required(meta, "source", fileName), keywords, body);
    }

    private static String required(Map<String, String> meta, String key, String fileName) {
        String value = meta.get(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException(fileName + ": thiếu thuộc tính '" + key + "'");
        }
        return value;
    }

    private static String read(Resource resource) {
        try (InputStream in = resource.getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Không đọc được " + resource.getFilename(), e);
        }
    }
}
