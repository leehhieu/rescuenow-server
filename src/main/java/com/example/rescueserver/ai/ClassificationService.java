package com.example.rescueserver.ai;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;

import com.example.rescueserver.ai.dto.ClassificationDto;
import com.example.rescueserver.ai.dto.ClassifyRequest;
import com.example.rescueserver.auth.CurrentUser;
import com.example.rescueserver.user.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.databind.ObjectMapper;

/**
 * UC-11: phân loại mô tả sự cố (bước phân tích của luồng tạo yêu cầu), đo thời gian, ghi
 * {@link AiClassificationLog} và trả {@link ClassificationDto}. Bộ phân loại không ném lỗi nên endpoint không bao giờ
 * lỗi vì AI (NFR-05).
 */
@Service
public class ClassificationService {

    private final IncidentClassifier classifier;
    private final AiClassificationLogRepository logRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final AiProperties properties;
    private final Clock clock;

    public ClassificationService(IncidentClassifier classifier, AiClassificationLogRepository logRepository,
                                 UserRepository userRepository, ObjectMapper objectMapper, AiProperties properties,
                                 Clock clock) {
        this.classifier = classifier;
        this.logRepository = logRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public ClassificationDto classify(CurrentUser currentUser, ClassifyRequest request) {
        ClassificationInput input = new ClassificationInput(request.description(), request.vehicleType());

        long start = System.nanoTime();
        ClassificationResult result = classifier.classify(input);
        int latencyMs = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - start) / 1_000_000);

        AiClassificationLog log = logRepository.save(new AiClassificationLog(
                userRepository.getReferenceById(currentUser.id()),
                TextNormalizer.inputHash(request.description(), request.vehicleType()),
                request.vehicleType(), result, resultJson(result), latencyMs, clock.instant()));

        return new ClassificationDto(log.getId(), result.category(), result.urgency(), result.suggestedServices(),
                result.confidence(), result.confidence() < properties.lowConfidenceThreshold(),
                result.explanation(), result.source());
    }

    /** Toàn bộ kết quả (không có mô tả gốc) — payload log, hệ thống không truy vấn bên trong. */
    private String resultJson(ClassificationResult result) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("category", result.category());
        json.put("urgency", result.urgency());
        json.put("suggestedServices", result.suggestedServices());
        json.put("confidence", result.confidence());
        json.put("explanation", result.explanation());
        json.put("source", result.source());
        json.put("fallbackReason", result.fallbackReason());
        return objectMapper.writeValueAsString(json);
    }
}
