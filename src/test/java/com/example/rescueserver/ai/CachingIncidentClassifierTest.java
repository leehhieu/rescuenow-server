package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.Test;

class CachingIncidentClassifierTest {

    private final AtomicInteger calls = new AtomicInteger();

    private IncidentClassifier delegateReturning(AiSource source) {
        return input -> {
            calls.incrementAndGet();
            return new ClassificationResult(IncidentCategory.TIRE, Urgency.MEDIUM, List.of(ServiceCode.TIRE_REPAIR),
                    0.8, "Thủng lốp.", source, source == AiSource.RULE ? FallbackReason.TIMEOUT : null);
        };
    }

    private CachingIncidentClassifier cachingOver(AiSource source) {
        return new CachingIncidentClassifier(delegateReturning(source), Duration.ofHours(24), 100);
    }

    @Test
    void sameDescriptionDifferentCaseAndSpacing_secondCallIsCacheHit() {
        CachingIncidentClassifier classifier = cachingOver(AiSource.LLM);

        ClassificationResult first = classifier.classify(
                new ClassificationInput("Xe bị thủng lốp", VehicleType.MOTORBIKE));
        ClassificationResult second = classifier.classify(
                new ClassificationInput("  XE bị   thủng LỐP ", VehicleType.MOTORBIKE));

        assertThat(first.source()).isEqualTo(AiSource.LLM);
        assertThat(second.source()).isEqualTo(AiSource.CACHE);
        assertThat(second.category()).isEqualTo(first.category());
        assertThat(calls).hasValue(1);
    }

    @Test
    void ruleResults_areNotCached() {
        CachingIncidentClassifier classifier = cachingOver(AiSource.RULE);
        ClassificationInput input = new ClassificationInput("Xe bị thủng lốp", VehicleType.MOTORBIKE);

        classifier.classify(input);
        ClassificationResult second = classifier.classify(input);

        assertThat(second.source()).isEqualTo(AiSource.RULE);
        assertThat(calls).hasValue(2);
    }

    @Test
    void differentVehicleType_isDifferentKey() {
        CachingIncidentClassifier classifier = cachingOver(AiSource.LLM);

        classifier.classify(new ClassificationInput("Xe bị thủng lốp", VehicleType.MOTORBIKE));
        ClassificationResult car = classifier.classify(new ClassificationInput("Xe bị thủng lốp", VehicleType.CAR));

        assertThat(car.source()).isEqualTo(AiSource.LLM);
        assertThat(calls).hasValue(2);
    }
}
