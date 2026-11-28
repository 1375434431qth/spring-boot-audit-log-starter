package com.qintianhong.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

class AuditMaskerTest {

    private final AuditMasker masker = new AuditMasker(
            List.of("password", "idCard", "token", "phone"));

    @Test
    void masksJsonStyleFields() {
        String payload = "[{\"orderNo\":\"A1001\",\"password\":\"p@ssw0rd\",\"idCard\":\"500101199901011234\"}]";

        String masked = masker.mask(payload);

        assertThat(masked).contains("\"A1001\"");
        assertThat(masked).doesNotContain("p@ssw0rd");
        assertThat(masked).doesNotContain("500101199901011234");
        assertThat(masked).contains("\"password\":\"***\"");
    }

    @Test
    void masksQueryStringStyleFields() {
        String payload = "phone=13800001111&password=123456&page=1";

        String masked = masker.mask(payload);

        assertThat(masked).isEqualTo("phone=***&password=***&page=1");
    }

    @Test
    void keepsPlainPayloadUntouched() {
        assertThat(masker.mask("[\"hello\"]")).isEqualTo("[\"hello\"]");
        assertThat(masker.mask(null)).isNull();
    }
}
