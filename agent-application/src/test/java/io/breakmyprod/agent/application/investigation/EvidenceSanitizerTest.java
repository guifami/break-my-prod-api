package io.breakmyprod.agent.application.investigation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EvidenceSanitizerTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "password=abc123 ok             | password=[REDACTED] ok",
        "API_KEY: abc123                | API_KEY: [REDACTED]",
        "Authorization: Bearer abc.def  | Authorization: Bearer [REDACTED]",
        "order of ana@example.com       | order of [EMAIL]",
        "db.pool.active=3               | db.pool.active=3"
    })
    void removesSecretsAndKeepsTheRest(String raw, String clean) {
        assertThat(new EvidenceSanitizer(200).sanitize(raw)).isEqualTo(clean);
    }

    @Test
    void keepsTheEndOfLongText() {
        assertThat(new EvidenceSanitizer(5).sanitize("old lines, newest")).isEqualTo("ewest");
    }
}
