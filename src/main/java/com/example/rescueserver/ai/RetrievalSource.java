package com.example.rescueserver.ai;

/** Cách trợ lý AI lấy đoạn hướng dẫn an toàn cho một lượt chat (RAG), ghi vào log để đo. */
public enum RetrievalSource {
    /** So khớp vector embedding (cosine). */
    EMBEDDING,
    /** Dự phòng: khớp từ khoá trên văn bản đã chuẩn hoá. */
    KEYWORD,
    /** Không tìm được đoạn nào đủ liên quan. */
    NONE
}
