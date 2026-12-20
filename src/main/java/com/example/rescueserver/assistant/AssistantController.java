package com.example.rescueserver.assistant;

import com.example.rescueserver.assistant.dto.ChatRequest;
import com.example.rescueserver.assistant.dto.ChatResponse;
import com.example.rescueserver.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Người dùng — trợ lý AI")
public class AssistantController {

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    @PostMapping("/api/assistant/chat")
    @Operation(summary = "Một lượt trò chuyện với trợ lý AI (UC-17, RAG): hướng dẫn an toàn từ kho kiến thức, phân "
            + "loại sự cố, thẻ đội cứu hộ phù hợp từ CSDL; LLM lỗi/chậm thì trả lời ở chế độ cơ bản (source = RULE), "
            + "không bao giờ lỗi vì AI")
    public ChatResponse chat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChatRequest request) {
        return assistantService.chat(CurrentUser.from(jwt), request);
    }
}
