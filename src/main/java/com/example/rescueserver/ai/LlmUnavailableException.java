package com.example.rescueserver.ai;

/** LLM không cho kết quả dùng được; {@link #reason()} cho biết vì sao (ghi log, đo tỉ lệ fallback). */
public class LlmUnavailableException extends RuntimeException {

    private final FallbackReason reason;

    public LlmUnavailableException(FallbackReason reason, String message) {
        this(reason, message, null);
    }

    public LlmUnavailableException(FallbackReason reason, String message, Throwable cause) {
        super(message, cause);
        this.reason = reason;
    }

    public FallbackReason reason() {
        return reason;
    }
}
