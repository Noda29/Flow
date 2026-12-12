package app.flow.dashboard.api;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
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

/** The facade over HTTP: one request returns every block the role should see, and only those. */
@IntegrationTest
@Transactional
class DashboardApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long anna;
    private long teacher;
    private long admin;

    @Autowired
    DashboardApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'anna@flow.kg', 'x', 'Гузеля К.', %d) returning id")
                .formatted(group));
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        admin = id("insert into users (role, email, password_hash, full_name) "
                + "values ('ADMIN', 'a@flow.kg', 'x', 'Админ') returning id");
        long subject = id("insert into subjects (name) values ('Типографика') returning id");
        long course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) "
                        .formatted(group, subject, teacher)
                + "returning id");
        long task = id(("insert into tasks (kind, title, author_id, course_offering_id, deadline, weight) values "
                        + "('TEACHER', 'Анализ отчётности', %d, %d, now() + interval '3 days', 1) returning id")
                .formatted(teacher, course));
        id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id".formatted(task, anna));
        jdbc.sql("insert into calendar_events (scope, title, starts_at, ends_at, owner_id) values "
                        + "('COLLEGE', 'День открытых дверей', now() + interval '2 days', now() + interval '2 days',"
                        + " :admin)")
                .param("admin", admin)
                .update();
        jdbc.sql("insert into notifications (recipient_id, type, title) values (:a, 'NEW_TASK', 'Новая задача')")
                .param("a", anna)
                .update();
    }

    @Test
    void should_returnStudentBlocks_when_studentOpensMainScreen() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", token(anna, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Гузеля К."))
                .andExpect(jsonPath(
                        "$.sections",
                        containsInAnyOrder("SCHEDULE", "MY_TASKS", "CHATS", "UPCOMING", "PROGRESS", "RISKS")))
                .andExpect(jsonPath("$.myTasks", hasSize(1)))
                .andExpect(jsonPath("$.myTasks[0].title").value("Анализ отчётности"))
                .andExpect(jsonPath("$.myTasks[0].author").value("Преподаватель"))
                .andExpect(jsonPath("$.chats", hasSize(1)))
                .andExpect(jsonPath("$.chats[0].title").value("D-23-2"))
                .andExpect(jsonPath("$.upcoming[0].title").value("День открытых дверей"))
                .andExpect(jsonPath("$.unreadNotifications").value(1))
                .andExpect(jsonPath("$.monthProgress.percent").isNumber())
                .andExpect(jsonPath("$.highRiskTasks").value(0))
                .andExpect(jsonPath("$.authoredTasks").value(nullValue()));
    }

    @Test
    void should_returnTeacherBlocks_when_teacherOpensMainScreen() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", token(teacher, "TEACHER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authoredTasks[0].assigned").value(1))
                .andExpect(jsonPath("$.myTasks").value(nullValue()))
                .andExpect(jsonPath("$.monthProgress").value(nullValue()));
    }

    @Test
    void should_returnOnlyUpcoming_when_adminOpensMainScreen() throws Exception {
        mvc.perform(get("/api/dashboard").header("Authorization", token(admin, "ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sections", containsInAnyOrder("UPCOMING")))
                .andExpect(jsonPath("$.todaySchedule").value(nullValue()))
                .andExpect(jsonPath("$.upcoming[0].title").value("День открытых дверей"));
    }

    private String token(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
