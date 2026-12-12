package app.flow.notification.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import app.flow.tasks.application.CreateCourseTaskCommand;
import app.flow.tasks.application.TaskService;
import app.flow.tasks.domain.TaskKind;
import com.jayway.jsonpath.JsonPath;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Events -> notifications -> the bell API, with REAL commits (AFTER_COMMIT listeners do not run inside a test
 * transaction). The test removes its own rows afterwards.
 */
@IntegrationTest
class NotificationFlowIT {

    private final MockMvc mvc;
    private final TaskService tasks;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long group;
    private long subject;
    private long anna;
    private long teacher;
    private long course;

    @Autowired
    NotificationFlowIT(MockMvc mvc, TaskService tasks, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.tasks = tasks;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('NOTIFY-IT') returning id");
        subject = id("insert into subjects (name) values ('Notify IT') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'notify-anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 'notify-teacher@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from tasks where course_offering_id = :c")
                .param("c", course)
                .update(); // cascades
        jdbc.sql("delete from course_offerings where id = :c")
                .param("c", course)
                .update();
        jdbc.sql("delete from users where id in (:ids)")
                .param("ids", List.of(anna, teacher))
                .update();
        jdbc.sql("delete from subjects where id = :s").param("s", subject).update();
        jdbc.sql("delete from study_groups where id = :g").param("g", group).update();
    }

    @Test
    void should_notifyBothSides_when_taskIsAssignedSubmittedAndAccepted() throws Exception {
        long task = tasks.createCourseTask(
                teacher,
                TaskKind.TEACHER,
                new CreateCourseTaskCommand(
                        "Эссе", null, course, null, Instant.now().plus(Duration.ofDays(7)), null, null, null));

        as(anna, get("/api/notifications/unread-count"))
                .andExpect(jsonPath("$.unread").value(1));
        as(anna, get("/api/notifications"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("NEW_TASK"))
                .andExpect(jsonPath("$.items[0].body").value("«Эссе»"))
                .andExpect(jsonPath("$.items[0].taskId").value(task));

        tasks.advance(anna, task);
        tasks.advance(anna, task);
        as(teacher, get("/api/notifications"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("WORK_SUBMITTED"))
                .andExpect(jsonPath("$.items[0].body").value("Анна сдал(а) «Эссе»"));

        tasks.accept(teacher, task, anna);
        String body = as(anna, get("/api/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.items[0].type").value("WORK_ACCEPTED"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        long newest = ((Number) JsonPath.read(body, "$.items[0].id")).longValue();
        as(anna, post("/api/notifications/" + newest + "/read"))
                .andExpect(jsonPath("$.read").value(true));
        as(teacher, post("/api/notifications/" + newest + "/read")).andExpect(status().isNotFound());
        as(anna, post("/api/notifications/read-all"))
                .andExpect(jsonPath("$.marked").value(1));
        as(anna, get("/api/notifications/unread-count"))
                .andExpect(jsonPath("$.unread").value(0));
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder r) throws Exception {
        String role = userId == teacher ? "TEACHER" : "STUDENT";
        return mvc.perform(r.header("Authorization", TestTokens.bearer(encoder, properties, userId, role)));
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
