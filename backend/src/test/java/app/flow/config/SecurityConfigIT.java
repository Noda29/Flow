package app.flow.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Security filter chain without any business controller: 401 vs 403 vs "passed security" (404 on an unknown path).
 */
@IntegrationTest
class SecurityConfigIT {

    private static final String UNKNOWN_API = "/api/does-not-exist";
    private static final String UNKNOWN_ADMIN_API = "/api/admin/does-not-exist";

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    @Autowired
    SecurityConfigIT(MockMvc mvc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @Test
    void should_return401Problem_when_apiCalledWithoutToken() throws Exception {
        mvc.perform(get(UNKNOWN_API))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.title").value("Требуется вход"));
    }

    @Test
    void should_return401Problem_when_tokenIsGarbage() throws Exception {
        mvc.perform(get(UNKNOWN_API).header("Authorization", "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void should_passSecurity_when_tokenIsValid() throws Exception {
        mvc.perform(get(UNKNOWN_API)
                        .header("Authorization", bearer(token("STUDENT", properties.issuer(), Instant.now()))))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return401_when_tokenSignedWithAnotherKey() throws Exception {
        JwtEncoder foreign = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(
                        "another-secret-key-with-at-least-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                .algorithm(MacAlgorithm.HS256)
                .build();
        String token = encode(foreign, claims("ADMIN", properties.issuer(), Instant.now()));

        mvc.perform(get(UNKNOWN_API).header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return401_when_tokenExpired() throws Exception {
        String token = token("STUDENT", properties.issuer(), Instant.now().minus(Duration.ofDays(1)));

        mvc.perform(get(UNKNOWN_API).header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return401_when_issuerIsForeign() throws Exception {
        String token = token("STUDENT", "someone-else", Instant.now());

        mvc.perform(get(UNKNOWN_API).header("Authorization", bearer(token))).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return403_when_nonAdminCallsAdminApi() throws Exception {
        String token = token("TEACHER", properties.issuer(), Instant.now());

        mvc.perform(get(UNKNOWN_ADMIN_API).header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.title").value("Доступ запрещён"));
    }

    @Test
    void should_passSecurity_when_adminCallsAdminApi() throws Exception {
        String token = token("ADMIN", properties.issuer(), Instant.now());

        mvc.perform(get(UNKNOWN_ADMIN_API).header("Authorization", bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_serveOpenApi_when_noToken() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    private String token(String role, String issuer, Instant issuedAt) {
        return encode(encoder, claims(role, issuer, issuedAt));
    }

    private static JwtClaimsSet claims(String role, String issuer, Instant issuedAt) {
        return JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("1")
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(Duration.ofHours(1)))
                .claim(SecurityConfig.ROLE_CLAIM, role)
                .build();
    }

    private static String encode(JwtEncoder encoder, JwtClaimsSet claims) {
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }
}
