package app.flow.notes.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class NoteApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long anna;
    private long boris;
    private long ownCourse;
    private long otherCourse;

    @Autowired
    NoteApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long groupA = id("insert into study_groups (code) values ('D-23-2') returning id");
        long groupB = id("insert into study_groups (code) values ('D-23-1') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(groupA));
        boris = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'boris@flow.kg', 'x', 'Борис', %d) returning id")
                .formatted(groupA));
        long teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        long subject = id("insert into subjects (name) values ('UX-UI') returning id");
        ownCourse =
                id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                        .formatted(groupA, subject, teacher));
        otherCourse =
                id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                        .formatted(groupB, subject, teacher));
    }

    @Test
    void should_createSearchEditAndDelete_when_owner() throws Exception {
        String body = as(anna, post("/api/notes"), note("Конспект UX", ownCourse))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.courseId").value(ownCourse))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        as(anna, get("/api/notes?q=ux"), null)
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].title").value("Конспект UX"));
        as(anna, put("/api/notes/" + id), note("Конспект UI", null))
                .andExpect(jsonPath("$.title").value("Конспект UI"))
                .andExpect(jsonPath("$.courseId").doesNotExist());
        as(anna, delete("/api/notes/" + id), null).andExpect(status().isNoContent());
    }

    @Test
    void should_hideNote_when_anotherStudentAsks() throws Exception {
        String body = as(anna, post("/api/notes"), note("Личное", null))
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        as(boris, get("/api/notes/" + id), null).andExpect(status().isNotFound());
        as(boris, delete("/api/notes/" + id), null).andExpect(status().isNotFound());
    }

    @Test
    void should_return403_when_noteLinksCourseOfAnotherGroup() throws Exception {
        as(anna, post("/api/notes"), note("Чужой курс", otherCourse)).andExpect(status().isForbidden());
    }

    private static String note(String title, Long courseId) {
        return "{\"title\": \"%s\", \"content\": \"текст\", \"courseId\": %s}".formatted(title, courseId);
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request, String json) throws Exception {
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, "STUDENT"));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
