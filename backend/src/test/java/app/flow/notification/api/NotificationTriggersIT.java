package app.flow.notification.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.community.application.CommunityService;
import app.flow.config.JwtProperties;
import app.flow.feed.application.CommentService;
import app.flow.notification.application.NotificationService;
import app.flow.tasks.application.CreateCourseTaskCommand;
import app.flow.tasks.application.TaskService;
import app.flow.tasks.domain.TaskKind;
import java.math.BigDecimal;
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
 * The new reasons for a notification, end to end on PostgreSQL with REAL commits (AFTER_COMMIT listeners do not run
 * inside a test transaction): a grade, an approaching deadline (idempotent across runs of the job), a direct message
 * and a comment (one unread line per chat / post, nobody is told about their own action). Scheduling is off in the
 * test profile, so the reminder job is called directly. The test removes its own rows afterwards.
 */
@IntegrationTest
class NotificationTriggersIT {

    private final MockMvc mvc;
    private final TaskService tasks;
    private final NotificationService notifications;
    private final CommunityService community;
    private final CommentService comments;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long group;
    private long subject;
    private long anna;
    private long boris;
    private long teacher;
    private long course;

    @Autowired
    NotificationTriggersIT(
            MockMvc mvc,
            TaskService tasks,
            NotificationService notifications,
            CommunityService community,
            CommentService comments,
            JdbcClient jdbc,
            JwtEncoder encoder,
            JwtProperties properties) {
        this.mvc = mvc;
        this.tasks = tasks;
        this.notifications = notifications;
        this.community = community;
        this.comments = comments;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('TRIGGER-IT') returning id");
        subject = id("insert into subjects (name) values ('Trigger IT') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'trigger-anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        boris = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'trigger-boris@flow.kg', 'x', 'Борис', %d) returning id")
                .formatted(group));
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 'trigger-teacher@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from tasks where course_offering_id = :c")
                .param("c", course)
                .update(); // cascades to assignments and their notifications
        jdbc.sql("delete from course_offerings where id = :c")
                .param("c", course)
                .update();
        // Chats, messages, posts, comments and notifications of these users go with them (ON DELETE CASCADE).
        jdbc.sql("delete from users where id in (:ids)")
                .param("ids", List.of(anna, boris, teacher))
                .update();
        jdbc.sql("delete from subjects where id = :s").param("s", subject).update();
        jdbc.sql("delete from study_groups where id = :g").param("g", group).update();
    }

    @Test
    void should_tellStudentScore_when_teacherGradesAcceptedWork() throws Exception {
        long task = courseTask("Эссе", Duration.ofDays(7));
        tasks.advance(anna, task);
        tasks.advance(anna, task);
        tasks.accept(teacher, task, anna);

        tasks.grade(teacher, task, anna, new BigDecimal("8.5"));
        tasks.grade(teacher, task, anna, new BigDecimal("8.50")); // the same score again: no second notification

        as(anna, get("/api/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.items[?(@.type == 'TASK_GRADED')]", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("TASK_GRADED"))
                .andExpect(jsonPath("$.items[0].title").value("Выставлена оценка"))
                .andExpect(jsonPath("$.items[0].body").value("«Эссе»: 8,5 из 10"))
                .andExpect(jsonPath("$.items[0].taskId").value(task));
    }

    @Test
    void should_remindOncePerTask_when_jobRunsAgainAndAgain() throws Exception {
        long soon = courseTask("Скоро", Duration.ofHours(5));
        courseTask("Не скоро", Duration.ofDays(3));
        // Boris has already handed the work in: nothing to remind him about.
        tasks.advance(boris, soon);
        tasks.advance(boris, soon);

        notifications.remindApproachingDeadlines(Duration.ofHours(24));
        int secondRun = notifications.remindApproachingDeadlines(Duration.ofHours(24));

        assertThat(secondRun).isZero();
        assertThat(deadlineReminders(anna)).isEqualTo(1);
        assertThat(deadlineReminders(boris)).isZero();
        as(anna, get("/api/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.items[?(@.type == 'DEADLINE_SOON')].taskId", hasSize(1)))
                .andExpect(
                        jsonPath("$.items[?(@.type == 'DEADLINE_SOON')].body").value("«Скоро»: до срока меньше суток"));

        // Read or not, the reminder for this task is never repeated.
        as(anna, post("/api/notifications/read-all"));
        notifications.remindApproachingDeadlines(Duration.ofHours(24));
        assertThat(deadlineReminders(anna)).isEqualTo(1);
    }

    @Test
    void should_keepOneUnreadLinePerChat_when_directMessagesArrive() throws Exception {
        long chat = community.openDirect(boris, anna);

        community.send(boris, chat, "Привет");
        community.send(boris, chat, "Ты тут?");

        as(anna, get("/api/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("NEW_MESSAGE"))
                .andExpect(jsonPath("$.items[0].body").value("Борис: Привет"));
        assertThat(count(boris, "NEW_MESSAGE")).isZero(); // nobody hears about their own message

        as(anna, post("/api/notifications/read-all"));
        community.send(boris, chat, "Ответь, пожалуйста");

        assertThat(count(anna, "NEW_MESSAGE")).isEqualTo(2);
        as(anna, get("/api/notifications/unread-count"))
                .andExpect(jsonPath("$.unread").value(1));
    }

    @Test
    void should_tellPostAuthorOnly_when_othersComment() throws Exception {
        long postId =
                id("insert into posts (author_id, body, created_at) values (%d, 'Ищу команду', now()) returning id"
                        .formatted(anna));

        comments.add(anna, postId, "Пишите в личку"); // own comment: no notification
        comments.add(boris, postId, "Я в деле");
        comments.add(teacher, postId, "Удачи!"); // still unread: no second line

        as(anna, get("/api/notifications?unreadOnly=true"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].type").value("NEW_COMMENT"))
                .andExpect(jsonPath("$.items[0].title").value("Новый комментарий к вашему посту"))
                .andExpect(jsonPath("$.items[0].body").value("Борис: Я в деле"));

        // The notification disappears together with the post.
        jdbc.sql("delete from posts where id = :p").param("p", postId).update();
        assertThat(count(anna, "NEW_COMMENT")).isZero();
    }

    private long courseTask(String title, Duration dueIn) {
        return tasks.createCourseTask(
                teacher,
                TaskKind.TEACHER,
                new CreateCourseTaskCommand(
                        title, null, course, null, Instant.now().plus(dueIn), null, BigDecimal.TEN, null));
    }

    private long deadlineReminders(long userId) {
        return count(userId, "DEADLINE_SOON");
    }

    private long count(long userId, String type) {
        return jdbc.sql("select count(*) from notifications where recipient_id = :u and type = :t")
                .param("u", userId)
                .param("t", type)
                .query(Long.class)
                .single();
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder r) throws Exception {
        String role = userId == teacher ? "TEACHER" : "STUDENT";
        return mvc.perform(r.header("Authorization", TestTokens.bearer(encoder, properties, userId, role)));
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
