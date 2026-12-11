package app.flow.identity.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class AdminUserControllerIT {

    private static final String URL = "/api/admin/users";

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long groupId;

    @Autowired
    AdminUserControllerIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void createGroup() {
        groupId = jdbc.sql("insert into study_groups (code) values ('D-23-2') returning id")
                .query(Long.class)
                .single();
    }

    @Test
    void should_create201AndAllowLogin_when_adminCreatesStudent() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "New.Student@flow.kg", "password": "student-pass", "fullName": "Новый Студент",
                         "role": "STUDENT", "groupId": %d}
                        """.formatted(groupId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.email").value("new.student@flow.kg"))
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.password").doesNotExist());

        // The new account works right away: password was hashed and stored correctly.
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                        {"email": "new.student@flow.kg", "password": "student-pass"}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.role").value("STUDENT"));
    }

    @Test
    void should_create201_when_adminCreatesTeacher() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "t@flow.kg", "password": "teacher-pass", "fullName": "Преподаватель",
                         "role": "TEACHER", "department": "Кафедра ИТ"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("TEACHER"));
    }

    @Test
    void should_return403_when_teacherTriesToCreateUser() throws Exception {
        mvc.perform(create(asRole("TEACHER"), adminBody("x@flow.kg"))).andExpect(status().isForbidden());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(adminBody("x@flow.kg")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void should_return409_when_emailAlreadyUsedInAnotherCase() throws Exception {
        mvc.perform(create(asRole("ADMIN"), adminBody("dup@flow.kg"))).andExpect(status().isCreated());

        mvc.perform(create(asRole("ADMIN"), adminBody("DUP@flow.kg")))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void should_return400_when_studentHasNoGroup() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "s@flow.kg", "password": "student-pass", "fullName": "Студент", "role": "STUDENT"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("group")));
    }

    @Test
    void should_return400_when_teacherGetsGroup() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "t@flow.kg", "password": "teacher-pass", "fullName": "Преподаватель",
                         "role": "TEACHER", "department": "Кафедра ИТ", "groupId": %d}
                        """.formatted(groupId))).andExpect(status().isBadRequest());
    }

    @Test
    void should_return404_when_groupDoesNotExist() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "s@flow.kg", "password": "student-pass", "fullName": "Студент",
                         "role": "STUDENT", "groupId": 999999}
                        """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("999999")));
    }

    @Test
    void should_return400WithFieldErrors_when_bodyInvalid() throws Exception {
        mvc.perform(create(asRole("ADMIN"), """
                        {"email": "bad", "password": "short", "fullName": "", "role": null}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.password").exists())
                .andExpect(jsonPath("$.errors.fullName").exists())
                .andExpect(jsonPath("$.errors.role").exists());
    }

    private RequestBuilder create(String authorization, String json) {
        return post(URL)
                .header("Authorization", authorization)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json);
    }

    private String asRole(String role) {
        return TestTokens.bearer(encoder, properties, 1L, role);
    }

    private static String adminBody(String email) {
        return """
                {"email": "%s", "password": "admin-pass", "fullName": "Админ", "role": "ADMIN"}
                """.formatted(email);
    }
}
