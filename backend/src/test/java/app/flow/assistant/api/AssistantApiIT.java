package app.flow.assistant.api;

import static org.hamcrest.Matchers.anyOf;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.assistant.application.AssistantRequest;
import app.flow.config.JwtProperties;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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

/**
 * The assistant over HTTP. Inside a test transaction the AFTER_COMMIT listener does not run, so the tests use the
 * "recalculate-risks" command to fill task_risk_scores, exactly as a student could.
 */
@IntegrationTest
@Transactional
class AssistantApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long student;
    private long teacher;

    @Autowired
    AssistantApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        student = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 's@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        personalTask("Срочное эссе", "now() + interval '10 hours'");
        personalTask("Спокойный проект", "now() + interval '20 days'");
    }

    @Test
    void should_listActions_when_asked() throws Exception {
        as(student, get("/api/assistant/actions"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[?(@.id == 'make-plan')].title").value("Составить план"));
    }

    @Test
    void should_scoreRankAndPlan_when_studentUsesCommands() throws Exception {
        as(student, post("/api/assistant/actions/recalculate-risks"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Оценка обновлена, задач: 2"));

        as(student, get("/api/assistant/risks"), null)
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].title").value("Срочное эссе"))
                .andExpect(jsonPath("$[0].scorer").value(anyOf(is("ONNX"), is("RULE_BASED"))))
                // 10 hours left and not started; the 20-day project gives no reason at all.
                .andExpect(jsonPath("$[0].reasons", contains("До дедлайна менее 24 ч", "Задача ещё не взята в работу")))
                .andExpect(jsonPath("$[1].reasons", hasSize(0)));

        as(student, post("/api/assistant/actions/show-risks"), null)
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].title").value("Срочное эссе"));

        as(student, post("/api/assistant/actions/make-plan"), "{\"params\": {\"days\": \"3\", \"perDay\": \"1\"}}")
                .andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.message", containsString("План на 3 дн.")));

        as(student, get("/api/assistant/plan?mode=EARLIEST_DEADLINE&days=2&perDay=1"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mode").value("EARLIEST_DEADLINE"))
                .andExpect(jsonPath("$.days", hasSize(2)))
                .andExpect(jsonPath("$.days[0].entries[0].title").value("Срочное эссе"))
                .andExpect(jsonPath("$.days[0].entries[0].reasons[0]").value("До дедлайна менее 24 ч"));
    }

    @Test
    void should_return404_when_actionUnknown() throws Exception {
        as(student, post("/api/assistant/actions/find-ideas"), null).andExpect(status().isNotFound());
    }

    @Test
    void should_return400_when_paramInvalid() throws Exception {
        as(student, post("/api/assistant/actions/make-plan"), "{\"params\": {\"mode\": \"FASTEST\"}}")
                .andExpect(status().isBadRequest());
        as(student, get("/api/assistant/plan?days=40"), null).andExpect(status().isBadRequest());
    }

    @Test
    void should_return400_when_paramsNullTooManyOrTooLong() throws Exception {
        as(student, post("/api/assistant/actions/make-plan"), "{\"params\": {\"days\": null}}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").exists());

        String eleven = IntStream.rangeClosed(0, AssistantRequest.MAX_PARAMS)
                .mapToObj(i -> "\"p%d\": \"v\"".formatted(i))
                .collect(Collectors.joining(", ", "{\"params\": {", "}}"));
        as(student, post("/api/assistant/actions/make-plan"), eleven).andExpect(status().isBadRequest());

        String longValue = "x".repeat(AssistantRequest.MAX_VALUE_LENGTH + 1);
        as(student, post("/api/assistant/actions/make-plan"), "{\"params\": {\"mode\": \"%s\"}}".formatted(longValue))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return403_when_teacherUsesAssistant() throws Exception {
        as(teacher, get("/api/assistant/risks"), null).andExpect(status().isForbidden());
    }

    private void personalTask(String title, String deadline) {
        long task = jdbc.sql(("insert into tasks (kind, title, author_id, deadline, created_at) values "
                                + "('PERSONAL', :title, %d, %s, now() - interval '1 day') returning id")
                        .formatted(student, deadline))
                .param("title", title)
                .query(Long.class)
                .single();
        id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id".formatted(task, student));
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request, String json) throws Exception {
        String role = jdbc.sql("select role from users where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, role));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
