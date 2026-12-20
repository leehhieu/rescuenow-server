package com.example.rescueserver.assistant.dto;

import static com.example.rescueserver.common.validation.ValidationMessages.trim;

import com.example.rescueserver.common.validation.ValidationMessages;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Một tin nhắn của hội thoại (app giữ lịch sử, server không lưu nguyên văn). */
public record ChatMessageDto(
        @NotNull(message = ValidationMessages.CHAT_ROLE_REQUIRED) ChatRole role,

        @NotNull(message = ValidationMessages.CHAT_TEXT)
        @Size(min = 1, max = 500, message = ValidationMessages.CHAT_TEXT)
        String text) {

    public ChatMessageDto {
        text = trim(text);
    }
}
