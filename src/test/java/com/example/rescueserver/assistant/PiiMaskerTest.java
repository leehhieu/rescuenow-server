package com.example.rescueserver.assistant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Che dữ liệu cá nhân trước khi gửi LLM (NFR-08). */
class PiiMaskerTest {

    @Test
    void phoneNumbers_inCommonFormats_areMasked() {
        assertThat(PiiMasker.mask("gọi tôi 0912345678 nhé")).isEqualTo("gọi tôi [SĐT] nhé");
        assertThat(PiiMasker.mask("sđt: 0912 345 678")).isEqualTo("sđt: [SĐT]");
        assertThat(PiiMasker.mask("số +84912345678.")).isEqualTo("số [SĐT].");
        assertThat(PiiMasker.mask("0912.345.678")).isEqualTo("[SĐT]");
    }

    @Test
    void plates_areMasked() {
        assertThat(PiiMasker.mask("xe biển 29A-123.45 bị hỏng")).isEqualTo("xe biển [BIỂN SỐ] bị hỏng");
        assertThat(PiiMasker.mask("biển 30E12345")).isEqualTo("biển [BIỂN SỐ]");
        assertThat(PiiMasker.mask("29C1-234.56")).isEqualTo("[BIỂN SỐ]");
    }

    @Test
    void ordinaryNumbers_andEmergencyNumbers_areKept() {
        String text = "đi được 15 km thì chết máy lúc 10 giờ, gọi 115 hoặc 113, km 25+300";
        assertThat(PiiMasker.mask(text)).isEqualTo(text);
        assertThat(PiiMasker.stripPhones("gọi 114 ngay")).isEqualTo("gọi 114 ngay");
    }
}
