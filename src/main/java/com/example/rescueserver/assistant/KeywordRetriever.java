package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.RetrievalSource;
import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.ai.TextNormalizer.NormalizedText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Truy xuất dự phòng bằng từ khoá (không cần mạng): điểm của một đoạn = tổng số từ của các cụm từ khoá xuất hiện
 * trọn vẹn trong tin nhắn (cụm càng dài càng cụ thể), cộng {@link #CATEGORY_BONUS} nếu đoạn cùng loại sự cố với
 * gợi ý của bộ luật. Chỉ trả đoạn có ít nhất một cụm khớp. Tin nhắn có dấu thì so trên dạng còn dấu ("đang chạy" không
 * khớp "đang cháy"); tin nhắn gõ không dấu thì so trên dạng không dấu.
 */
public class KeywordRetriever implements KnowledgeRetriever {

    static final int CATEGORY_BONUS = 2;

    private final KnowledgeBase knowledgeBase;

    public KeywordRetriever(KnowledgeBase knowledgeBase) {
        this.knowledgeBase = knowledgeBase;
    }

    @Override
    public Retrieval retrieve(Query query) {
        NormalizedText text = TextNormalizer.normalize(query.text());
        record Scored(KnowledgeChunk chunk, int score) {
        }
        List<Scored> scored = new ArrayList<>();
        for (KnowledgeChunk chunk : knowledgeBase.chunks()) {
            if (!chunk.appliesTo(query.vehicleType())) {
                continue;
            }
            int keywordScore = keywordScore(chunk, text);
            if (keywordScore > 0) {
                int bonus = query.categoryHint() != null && query.categoryHint() == chunk.category() ? CATEGORY_BONUS : 0;
                scored.add(new Scored(chunk, keywordScore + bonus));
            }
        }
        List<KnowledgeChunk> top = scored.stream()
                .sorted(Comparator.comparingInt(Scored::score).reversed())
                .limit(query.limit())
                .map(Scored::chunk)
                .toList();
        return top.isEmpty() ? Retrieval.none() : new Retrieval(top, RetrievalSource.KEYWORD);
    }

    /** Tổng số từ của các cụm từ khoá của {@code chunk} có trong tin nhắn; 0 nếu không khớp cụm nào. */
    static int keywordScore(KnowledgeChunk chunk, NormalizedText text) {
        boolean accented = hasDiacritics(text.accented());
        int score = 0;
        for (String keyword : chunk.keywords()) {
            String phrase = accented ? keyword : TextNormalizer.plain(keyword);
            if (text.containsPhrase(phrase, accented)) {
                score += keyword.split(" ").length;
            }
        }
        return score;
    }

    static boolean hasDiacritics(String text) {
        return text.chars().anyMatch(c -> c > 127);
    }
}
