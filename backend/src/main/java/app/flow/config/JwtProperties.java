package app.flow.config;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT settings bound from {@code flow.security.jwt.*}. The secret comes from the {@code JWT_SECRET} environment
 * variable and is never committed.
 *
 * @param secret HS256 key; at least 32 bytes (256 bits), as required by the algorithm
 * @param issuer value of the {@code iss} claim, checked on every request
 * @param ttl lifetime of a normal session token
 * @param rememberMeTtl lifetime when "Запомнить меня" is checked
 */
@ConfigurationProperties(prefix = "flow.security.jwt")
public record JwtProperties(String secret, String issuer, Duration ttl, Duration rememberMeTtl) {

    private static final int MIN_SECRET_BYTES = 32;
    /** Prefix of the placeholders in .env*.example; such a value is public, so tokens signed with it are forgeable. */
    static final String PLACEHOLDER_PREFIX = "change-me";

    public JwtProperties {
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException(
                    "flow.security.jwt.secret (JWT_SECRET) must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        if (secret.startsWith(PLACEHOLDER_PREFIX)) {
            throw new IllegalArgumentException(
                    "flow.security.jwt.secret (JWT_SECRET) is still the example placeholder; generate a real one");
        }
        Objects.requireNonNull(issuer, "flow.security.jwt.issuer must be set");
        Objects.requireNonNull(ttl, "flow.security.jwt.ttl must be set");
        Objects.requireNonNull(rememberMeTtl, "flow.security.jwt.remember-me-ttl must be set");
    }

    public SecretKey secretKey() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
