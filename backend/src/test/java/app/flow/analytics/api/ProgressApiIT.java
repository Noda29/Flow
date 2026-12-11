package app.flow.analytics.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class ProgressApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long student;
    private long teacher;

    @Autowired
    ProgressApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = jdbc.sql("insert into study_groups (code) values ('D-23-2') returning id")
                .query(Long.class)
                .single();
        student = jdbc.sql("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 's@flow.kg', 'x', 'Анна', :g) returning id")
                .param("g", group)
                .query(Long.class)
                .single();
        teacher = jdbc.sql("insert into users (role, email, password_hash, full_name, department) "
                        + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id")
                .query(Long.class)
                .single();
    }

    @Test
    void should_answerEveryProgressEndpoint_when_student() throws Exception {
        mvc.perform(get("/api/progress/month?month=2025-03").header("Authorization", token(student, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.month").value("2025-03"))
                .andExpect(jsonPath("$.percent").value(0));
        mvc.perform(get("/api/progress/week?date=2025-03-12").header("Authorization", token(student, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekStart").value("2025-03-10"))
                .andExpect(jsonPath("$.days", hasSize(7)));
        mvc.perform(get("/api/progress/trend?weeks=4").header("Authorization", token(student, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
        mvc.perform(get("/api/progress/courses").header("Authorization", token(student, "STUDENT")))
                .andExpect(status().isOk());
    }

    @Test
    void should_return400_when_trendTooLong() throws Exception {
        mvc.perform(get("/api/progress/trend?weeks=27").header("Authorization", token(student, "STUDENT")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return403_when_teacherAsksForProgress() throws Exception {
        mvc.perform(get("/api/progress/month").header("Authorization", token(teacher, "TEACHER")))
                .andExpect(status().isForbidden());
    }

    private String token(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }
}
