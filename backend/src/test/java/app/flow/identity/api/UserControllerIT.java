package app.flow.identity.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import app.flow.identity.domain.Admin;
import app.flow.identity.domain.UserRepository;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class UserControllerIT {

    private final MockMvc mvc;
    private final UserRepository users;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    @Autowired
    UserControllerIT(MockMvc mvc, UserRepository users, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.users = users;
        this.encoder = encoder;
        this.properties = properties;
    }

    @Test
    void should_returnCurrentUser_when_tokenValid() throws Exception {
        Admin admin = users.save(new Admin("me@flow.kg", "$2a$10$x", "Я Админ", Instant.now()));

        mvc.perform(get("/api/users/me").header("Authorization", bearer(admin.getId(), "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(admin.getId()))
                .andExpect(jsonPath("$.email").value("me@flow.kg"))
                .andExpect(jsonPath("$.fullName").value("Я Админ"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return404Problem_when_userFromTokenNoLongerExists() throws Exception {
        mvc.perform(get("/api/users/me").header("Authorization", bearer(999_999L, "STUDENT")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    private String bearer(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }
}
