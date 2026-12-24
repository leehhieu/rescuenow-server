package com.example.rescueserver.assistant;

import com.example.rescueserver.ai.TextNormalizer;
import com.example.rescueserver.assistant.dto.ChatMessageDto;
import com.example.rescueserver.assistant.dto.ChatRole;
import com.example.rescueserver.common.domain.VehicleType;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Hội thoại đã che dữ liệu cá nhân, sẵn cho các bước sau.
 *
 * @param messages tin nhắn theo thứ tự, tin cuối là của người dùng
 */
public record AssistantInput(List<ChatMessageDto> messages, VehicleType vehicleType) {

    /** Dưới số ký tự này thì không gọi LLM (ADR-022), trừ khi khớp từ khoá sự cố / nguy hiểm. */
    static final int MIN_CHARS = 5;
    /** Lời kêu cứu ngắn (không dấu) luôn được xử lý đầy đủ: "cháy", "cứu", "SOS", số khẩn cấp. */
    private static final Set<String> SHORT_DISTRESS = Set.of("chay", "cuu", "sos", "113", "114", "115");

    public AssistantInput {
        messages = List.copyOf(messages);
    }

    public static AssistantInput masked(List<ChatMessageDto> raw, VehicleType vehicleType) {
        return new AssistantInput(raw.stream()
                .map(m -> m.role() == ChatRole.USER ? new ChatMessageDto(m.role(), PiiMasker.mask(m.text())) : m)
                .toList(), vehicleType);
    }

    public String latestUserText() {
        return messages.getLast().text();
    }

    /** Mọi tin của người dùng nối lại — để phân loại theo luật, dò dấu hiệu nguy hiểm, tính hash log. */
    public String allUserText() {
        return String.join(". ", messages.stream().filter(m -> m.role() == ChatRole.USER).map(ChatMessageDto::text)
                .toList());
    }

    /** Cả cuộc trò chuyện người dùng mới gõ dưới {@link #MIN_CHARS} ký tự (vd "ab") — chưa có gì để phân tích. Lời kêu cứu ngắn không tính. */
    public boolean tooShort() {
        String text = allUserText();
        return TextNormalizer.accented(text).length() < MIN_CHARS
                && Arrays.stream(TextNormalizer.plain(text).split(" ")).noneMatch(SHORT_DISTRESS::contains);
    }

    /** Hai tin gần nhất của người dùng — truy vấn cho bộ truy xuất (giữ ngữ cảnh khi người dùng trả lời ngắn). */
    public String retrievalText() {
        List<String> users = messages.stream().filter(m -> m.role() == ChatRole.USER).map(ChatMessageDto::text)
                .toList();
        return String.join(". ", users.subList(Math.max(0, users.size() - 2), users.size()));
    }
}
