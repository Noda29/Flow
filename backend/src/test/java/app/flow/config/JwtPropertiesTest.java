package app.flow.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final Duration TTL = Duration.ofHours(8);
    private static final Duration REMEMBER_ME_TTL = Duration.ofDays(14);

    @Test
    void should_rejectStartup_when_secretShorterThan32Bytes() {
        assertThatThrownBy(() -> new JwtProperties("short-secret", "flow", TTL, REMEMBER_ME_TTL))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void should_rejectStartup_when_secretMissing() {
        assertThatThrownBy(() -> new JwtProperties(null, "flow", TTL, REMEMBER_ME_TTL))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_buildHmacKey_when_secretLongEnough() {
        JwtProperties properties = new JwtProperties("x".repeat(32), "flow", TTL, REMEMBER_ME_TTL);

        assertThat(properties.secretKey().getAlgorithm()).isEqualTo("HmacSHA256");
    }
}
