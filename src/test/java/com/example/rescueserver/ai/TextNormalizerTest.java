package com.example.rescueserver.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.rescueserver.common.domain.VehicleType;

import org.junit.jupiter.api.Test;

class TextNormalizerTest {

    @Test
    void plain_lowercasesRemovesDiacriticsAndPunctuation() {
        assertThat(TextNormalizer.plain("Xe bị THỦNG lốp!!")).isEqualTo("xe bi thung lop");
    }

    @Test
    void plain_convertsDStroke() {
        assertThat(TextNormalizer.plain("Đường đông, ĐI không được")).isEqualTo("duong dong di khong duoc");
    }

    @Test
    void plain_expandsAbbreviations() {
        assertThat(TextNormalizer.plain("k no dc")).isEqualTo("khong no duoc");
        assertThat(TextNormalizer.plain("xm het xang r, ko di đc")).isEqualTo("xe may het xang roi khong di duoc");
    }

    @Test
    void plain_collapsesWhitespace() {
        assertThat(TextNormalizer.plain("  hết \t xăng \n\n  rồi  ")).isEqualTo("het xang roi");
        assertThat(TextNormalizer.plain(null)).isEmpty();
    }

    @Test
    void plain_differentToneMarkPlacementGivesSameResult() {
        assertThat(TextNormalizer.plain("chìa khóa")).isEqualTo(TextNormalizer.plain("chìa khoá"));
    }

    @Test
    void accented_keepsDiacriticsSoChayAndChayDiffer() {
        assertThat(TextNormalizer.accented("Xe CHÁY rồi!!")).isEqualTo("xe cháy rồi");
        assertThat(TextNormalizer.accented("đang cháy")).isNotEqualTo(TextNormalizer.accented("đang chạy"));
        assertThat(TextNormalizer.plain("đang cháy")).isEqualTo(TextNormalizer.plain("đang chạy"));
    }

    @Test
    void inputHash_ignoresCaseAndSpacingButNotVehicleType() {
        String a = TextNormalizer.inputHash("Xe bị thủng lốp", VehicleType.MOTORBIKE);
        String b = TextNormalizer.inputHash("  xe BỊ   thủng lốp!! ", VehicleType.MOTORBIKE);
        String c = TextNormalizer.inputHash("Xe bị thủng lốp", VehicleType.CAR);
        assertThat(a).hasSize(64).isEqualTo(b).isNotEqualTo(c);
    }
}
