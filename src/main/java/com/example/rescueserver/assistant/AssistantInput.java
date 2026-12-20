package com.example.rescueserver.assistant;

import com.example.rescueserver.assistant.dto.ChatMessageDto;
import com.example.rescueserver.assistant.dto.ChatRole;
import com.example.rescueserver.common.domain.VehicleType;
import java.util.List;

/**
 * Hội thoại đã che dữ liệu cá nhân, sẵn cho các bước sau.
 *
 * @param messages tin nhắn theo thứ tự, tin cuối là của người dùng
 */
public record AssistantInput(List<ChatMessageDto> messages, VehicleType vehicleType) {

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

    /** Hai tin gần nhất của người dùng — truy vấn cho bộ truy xuất (giữ ngữ cảnh khi người dùng trả lời ngắn). */
    public String retrievalText() {
        List<String> users = messages.stream().filter(m -> m.role() == ChatRole.USER).map(ChatMessageDto::text)
                .toList();
        return String.join(". ", users.subList(Math.max(0, users.size() - 2), users.size()));
    }
}
