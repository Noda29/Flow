package app.flow.identity.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.config.JwtProperties;
import app.flow.identity.domain.AccessToken;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.User;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

class JwtTokenIssuerTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final JwtProperties PROPERTIES = new JwtProperties(
            "unit-test-secret-key-with-at-least-32-bytes", "flow", Duration.ofHours(8), Duration.ofDays(14));

    private final JwtTokenIssuer issuer = new JwtTokenIssuer(
            NimbusJwtEncoder.withSecretKey(PROPERTIES.secretKey())
                    .algorithm(MacAlgorithm.HS256)
                    .build(),
            PROPERTIES,
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_putIdRoleAndIssuerIntoClaims_when_issued() throws Exception {
        AccessToken token = issuer.issue(savedStudent(42L), false);

        Jwt jwt = decode(token.value());
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("STUDENT");
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("flow");
        assertThat(jwt.getIssuedAt()).isEqualTo(NOW);
    }

    @Test
    void should_expireIn8Hours_when_rememberMeOff() throws Exception {
        AccessToken token = issuer.issue(savedStudent(1L), false);

        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofHours(8)));
        assertThat(decode(token.value()).getExpiresAt()).isEqualTo(token.expiresAt());
    }

    @Test
    void should_expireIn14Days_when_rememberMeOn() throws Exception {
        AccessToken token = issuer.issue(savedStudent(1L), true);

        assertThat(token.expiresAt()).isEqualTo(NOW.plus(Duration.ofDays(14)));
    }

    @Test
    void should_refuse_when_userNotPersisted() {
        User unsaved = new Student("s@flow.kg", "$2a$10$x", "Студент", 1L, NOW);

        assertThatThrownBy(() -> issuer.issue(unsaved, false)).isInstanceOf(NullPointerException.class);
    }

    private static Jwt decode(String token) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(PROPERTIES.secretKey())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // NOW is fixed, so skip the expiry check here; real validation is covered by SecurityConfigIT.
        decoder.setJwtValidator(jwt -> OAuth2TokenValidatorResult.success());
        return decoder.decode(token);
    }

    /** Simulates an entity loaded from the database: the id is normally assigned by PostgreSQL. */
    private static Student savedStudent(Long id) throws ReflectiveOperationException {
        Student student = new Student("s@flow.kg", "$2a$10$x", "Студент", 1L, NOW);
        Field idField = User.class.getDeclaredField("id");
        idField.setAccessible(true);
        idField.set(student, id);
        return student;
    }
}
