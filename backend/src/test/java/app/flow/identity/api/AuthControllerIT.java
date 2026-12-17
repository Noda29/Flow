package app.flow.identity.api;

import static org.hamcrest.Matchers.emptyString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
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

    @Test
    void should_return429ProblemWithRetryAfter_when_tooManyFailedLoginsFromOneAddress() throws Exception {
        // The throttle is a singleton shared by every IT in this Spring context: an address used by no other test
        // keeps its counter isolated (MockMvc requests come from 127.0.0.1 by default).
        String attacker = "203.0.113.42";
        for (int i = 0; i < 10; i++) {
            mvc.perform(login("teacher@flow.kg", "wrong-password", false).with(from(attacker)))
                    .andExpect(status().isUnauthorized());
        }

        // The 11th attempt is refused even with the right password.
        mvc.perform(login("teacher@flow.kg", PASSWORD, false).with(from(attacker)))
                .andExpect(status().isTooManyRequests())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                // Seconds until the 5-minute window ends; a bit under 300, because the failed logins took time.
                .andExpect(header().string("Retry-After", matchesPattern("([1-9]|[1-9][0-9]|[12][0-9]{2}|300)")))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.title").value("Слишком много попыток"))
                .andExpect(jsonPath("$.detail", startsWith("Слишком много неудачных попыток входа")));

        // Another address is not affected.
        mvc.perform(login("teacher@flow.kg", PASSWORD, false).with(from("198.51.100.42")))
                .andExpect(status().isOk());
    }

    private static RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }

    private static MockHttpServletRequestBuilder login(String email, String password, boolean rememberMe) {
        String json = """
                {"email": "%s", "password": "%s", "rememberMe": %s}
                """.formatted(email, password, rememberMe);
        return post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
