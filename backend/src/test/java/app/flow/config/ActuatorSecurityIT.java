package app.flow.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Only {@code GET /actuator/health} is public (Docker HEALTHCHECK); every other actuator path is closed, even for ADMIN.
 */
@IntegrationTest
class ActuatorSecurityIT {

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    @Autowired
    ActuatorSecurityIT(MockMvc mvc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @Test
    void should_returnUpWithoutDetails_when_healthCalledWithoutToken() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
    }

    @Test
    void should_return401_when_otherActuatorEndpointCalledWithoutToken() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/info")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isUnauthorized());
    }

    @Test
    void should_denyEvenAdmin_when_otherActuatorEndpointCalled() throws Exception {
        String admin = "Bearer " + adminToken();

        mvc.perform(get("/actuator/env").header("Authorization", admin)).andExpect(status().isForbidden());
        mvc.perform(get("/actuator/beans").header("Authorization", admin)).andExpect(status().isForbidden());
    }

    @Test
    void should_notReturn200_when_healthCalledWithPost() throws Exception {
        mvc.perform(post("/actuator/health")).andExpect(status().is4xxClientError());
    }

    private String adminToken() {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.issuer())
                .subject("1")
                .issuedAt(now)
                .expiresAt(now.plus(Duration.ofHours(1)))
                .claim(SecurityConfig.ROLE_CLAIM, "ADMIN")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
