package com.example.rescueserver.assistant.dto;

/** Đoạn hướng dẫn đã dùng để trả lời (hiện thành chip "Nguồn: …" trên app). */
public record SourceDto(String id, String title, String source) {
}
