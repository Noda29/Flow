package app.flow.identity.api;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class AuthControllerIT {

    private static final String PASSWORD = "Str0ng-pass";

    private final MockMvc mvc;
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    @Autowired
    AuthControllerIT(MockMvc mvc, UserRepository users, PasswordEncoder passwordEncoder) {
        this.mvc = mvc;
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    @BeforeEach
    void createTeacher() {
        users.save(new Teacher(
                "teacher@flow.kg", passwordEncoder.encode(PASSWORD), "Анна Ивановна", "Кафедра ИТ", Instant.now()));
    }

    @Test
    void should_returnTokenUsableForApi_when_credentialsValid() throws Exception {
        String body = mvc.perform(login("Teacher@Flow.kg", PASSWORD, false))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken", not(emptyString())))
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresAt").exists())
                .andExpect(jsonPath("$.user.email").value("teacher@flow.kg"))
                .andExpect(jsonPath("$.user.role").value("TEACHER"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String token = JsonPath.read(body, "$.accessToken");

        // The issued token passes our own JwtDecoder: security lets the request through (404 = unknown path).
        mvc.perform(get("/api/does-not-exist").header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return401Problem_when_passwordWrong() throws Exception {
        mvc.perform(login("teacher@flow.kg", "wrong-password", false))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.detail").value("Неверный логин или пароль"));
    }

    @Test
    void should_return401WithSameMessage_when_emailUnknown() throws Exception {
        mvc.perform(login("ghost@flow.kg", PASSWORD, false))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Неверный логин или пароль"));
    }

    @Test
    void should_return400_when_emailMalformed() throws Exception {
        mvc.perform(login("not-an-email", PASSWORD, false))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void should_login_when_rememberMeOmitted() throws Exception {
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email": "teacher@flow.kg", "password": "%s"}
                        """.formatted(PASSWORD)))
                .andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.RequestBuilder login(
            String email, String password, boolean rememberMe) {
        String json = """
                {"email": "%s", "password": "%s", "rememberMe": %s}
                """.formatted(email, password, rememberMe);
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
