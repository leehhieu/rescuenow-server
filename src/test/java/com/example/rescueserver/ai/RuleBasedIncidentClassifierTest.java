package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.example.rescueserver.common.domain.IncidentCategory;
import com.example.rescueserver.common.domain.ServiceCode;
import com.example.rescueserver.common.domain.Urgency;
import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

/** Câu thử tự đặt, không lấy từ phần test của ai-eval (tránh "học tủ"). */
class RuleBasedIncidentClassifierTest {

    private final RuleBasedIncidentClassifier classifier = new RuleBasedIncidentClassifier();

    private ClassificationResult classify(String description) {
        return classifier.classify(new ClassificationInput(description, VehicleType.MOTORBIKE));
    }

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Xe máy bị thủng lốp ở cổng chợ               | TIRE
            xe bi xit lop sau, dat bo met qua            | TIRE
            xm thung lop r, k di dc                      | TIRE
            Ắc quy hết điện, không đề được               | BATTERY
            binh dien yeu, de khong len                  | BATTERY
            oto het binh acquy roi                       | BATTERY
            Xe hết xăng ở đầu ngõ                        | FUEL
            oto het dau r, can ng giup                   | FUEL
            Xe bị chết máy bên đường                     | ENGINE
            xe bi dut xich, khong di duoc                | ENGINE
            Xe bị va chạm với taxi, móp cửa              | ACCIDENT
            tai nan nho, xe mop dau                      | ACCIDENT
            Quên chìa khoá trong xe ở bãi đỗ             | LOCKOUT
            mat chia khoa xm o cho                       | LOCKOUT
            """)
    void eachCategory_recognisedWithOrWithoutDiacritics(String description, IncidentCategory expected) {
        ClassificationResult result = classify(description);
        assertThat(result.category()).isEqualTo(expected);
        assertThat(result.source()).isEqualTo(AiSource.RULE);
        assertThat(result.fallbackReason()).isNull();
        assertThat(result.confidence()).isBetween(0.5, 0.9);
        assertThat(result.suggestedServices()).isNotEmpty();
    }

    /** 4 gợi ý nhanh có sẵn trên app ({@code assistant_quick_suggestions}) phải nhận ra được khi không có LLM (lỗi #18). */
    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Xe thủng lốp                                 | TIRE
            Xe không nổ máy                              | ENGINE
            Hết xăng                                     | FUEL
            Xe bị ngập nước                              | ENGINE
            xe k no may, lop van con cung                | ENGINE
            Ô tô bị ngập nước dưới hầm                   | ENGINE
            """)
    void generalSymptoms_areConfidentEnoughToSuggestCompanies(String description, IncidentCategory expected) {
        ClassificationResult result = classify(description);
        assertThat(result.category()).isEqualTo(expected);
        assertThat(result.confidence()).isGreaterThanOrEqualTo(0.6);
    }

    /** "Không nổ máy" chỉ là triệu chứng: có cụm nêu nguyên nhân thì theo nguyên nhân (labeling-guide mục 2). */
    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource(delimiter = '|', textBlock = """
            Đề không lên, xe không nổ máy                | BATTERY
            Cạn xăng nên xe không nổ máy                 | FUEL
            Xe không nổ máy sau khi va chạm với xe tải   | ACCIDENT
            """)
    void namedCause_winsOverGeneralSymptom(String description, IncidentCategory expected) {
        ClassificationResult result = classify(description);
        assertThat(result.category()).isEqualTo(expected);
        assertThat(result.confidence()).isEqualTo(0.9);
    }

    @Test
    void collisionWithBleedingInjury_isAccidentCritical() {
        ClassificationResult result = classify("Va chạm với xe máy, có người bị thương chảy máu");
        assertThat(result.category()).isEqualTo(IncidentCategory.ACCIDENT);
        assertThat(result.urgency()).isEqualTo(Urgency.CRITICAL);
        assertThat(result.explanation()).contains("«chảy máu»");
    }

    @Test
    void explanation_listsKeywordsWithoutRedundantShorterOnes() {
        assertThat(classify("Xe bị thủng lốp trên cao tốc").explanation())
                .isEqualTo("Nhận diện theo từ khoá: «thủng lốp», «cao tốc»");
    }

    @Test
    void negatedInjury_isNotCritical() {
        ClassificationResult result = classify("Va chạm nhẹ ở ngã ba, không ai bị thương");
        assertThat(result.category()).isEqualTo(IncidentCategory.ACCIDENT);
        assertThat(result.urgency()).isEqualTo(Urgency.HIGH);
    }

    @Test
    void outOfFuelOnExpressway_isFuelHigh() {
        ClassificationResult result = classify("Ô tô hết xăng trên cao tốc");
        assertThat(result.category()).isEqualTo(IncidentCategory.FUEL);
        assertThat(result.urgency()).isEqualTo(Urgency.HIGH);
    }

    @Test
    void outOfFuelNearHome_isLow() {
        assertThat(classify("Hết xăng ngay gần nhà, không gấp").urgency()).isEqualTo(Urgency.LOW);
    }

    @Test
    void ridingThenEngineStops_isNotMistakenForFire() {
        ClassificationResult result = classify("Đang chạy xe thì tắt máy, đề mãi không lên");
        assertThat(result.urgency()).isNotEqualTo(Urgency.CRITICAL);
        assertThat(classify("Đang chạy thì xe bốc cháy").urgency()).isEqualTo(Urgency.CRITICAL);
    }

    @Test
    void childLockedInCar_isCritical() {
        ClassificationResult result = classify("Em bé bị khoá trong xe, chìa khoá để quên bên trong");
        assertThat(result.category()).isEqualTo(IncidentCategory.LOCKOUT);
        assertThat(result.urgency()).isEqualTo(Urgency.CRITICAL);
    }

    @Test
    void unknownDescription_isOtherWithLowConfidence() {
        ClassificationResult result = classify("xe lạ lắm");
        assertThat(result.category()).isEqualTo(IncidentCategory.OTHER);
        assertThat(result.confidence()).isEqualTo(0.3);
        assertThat(result.urgency()).isEqualTo(Urgency.MEDIUM);
        assertThat(result.suggestedServices()).containsExactly(ServiceCode.ONSITE_REPAIR);
        assertThat(result.explanation()).contains("vui lòng tự chọn loại sự cố");
    }

    @Test
    void twoIncidentsEqualStrength_haveLowerConfidenceThanClearCase() {
        double clear = classify("Xe bị thủng lốp giữa phố").confidence();
        double mixed = classify("Xe bị thủng lốp và hết xăng").confidence();
        assertThat(mixed).isLessThan(clear).isLessThan(0.6);
    }

    @Test
    void accidentWinsOverOtherIncidents() {
        assertThat(classify("Đâm vào cột điện, xe chết máy không nổ lại được").category())
                .isEqualTo(IncidentCategory.ACCIDENT);
    }

    @Test
    void phoneBatteryIsNotVehicleBattery() {
        assertThat(classify("Xe hết xăng, điện thoại cũng sắp hết pin").category()).isEqualTo(IncidentCategory.FUEL);
    }

    @Test
    void blownTire_putsTireReplaceFirst() {
        assertThat(classify("Xe bị nổ lốp sau").suggestedServices())
                .containsExactly(ServiceCode.TIRE_REPLACE, ServiceCode.TIRE_REPAIR);
        assertThat(classify("Xe bị thủng lốp sau").suggestedServices())
                .containsExactly(ServiceCode.TIRE_REPAIR, ServiceCode.TIRE_REPLACE);
    }

    @Test
    void brokenBattery_putsBatteryReplaceFirst() {
        assertThat(classify("Bình ắc quy hỏng rồi, cần thay bình mới").suggestedServices())
                .containsExactly(ServiceCode.BATTERY_REPLACE, ServiceCode.JUMP_START);
    }

    @Test
    void confidenceFormula() {
        assertThat(RuleBasedIncidentClassifier.confidence(0, 0)).isCloseTo(0.3, within(1e-9));
        assertThat(RuleBasedIncidentClassifier.confidence(6, 0)).isCloseTo(0.9, within(1e-9));
        assertThat(RuleBasedIncidentClassifier.confidence(6, 3)).isCloseTo(0.7, within(1e-9));
        assertThat(RuleBasedIncidentClassifier.confidence(3, 3)).isCloseTo(0.5, within(1e-9));
        assertThat(RuleBasedIncidentClassifier.confidence(1, 0)).isCloseTo(0.55, within(1e-9));
    }
}
