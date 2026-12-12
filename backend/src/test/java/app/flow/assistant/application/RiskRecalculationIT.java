package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.tasks.application.CreatePersonalTaskCommand;
import app.flow.tasks.application.TaskService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The Observer end to end: task changes are COMMITTED (no test transaction here, otherwise AFTER_COMMIT listeners
 * would never run), so the test cleans up its own rows afterwards.
 */
@IntegrationTest
class RiskRecalculationIT {

    private final TaskService tasks;
    private final JdbcClient jdbc;

    private long group;
    private long anna;

    @Autowired
    RiskRecalculationIT(TaskService tasks, JdbcClient jdbc) {
        this.tasks = tasks;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('RISK-IT') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'risk-it@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from tasks where author_id = :id").param("id", anna).update(); // cascades
        jdbc.sql("delete from users where id = :id").param("id", anna).update();
        jdbc.sql("delete from study_groups where id = :id").param("id", group).update();
    }

    @Test
    void should_scoreNewTaskAndForgetIt_when_createdThenFinished() {
        Instant soon = Instant.now().plus(Duration.ofHours(10));
        long task = tasks.createPersonal(anna, new CreatePersonalTaskCommand("Эссе", null, null, soon));

        Map<String, Object> stored = riskOf(task);
        assertThat(stored.get("scorer")).isIn("ONNX", "RULE_BASED"); // ONNX when risk.onnx loads, else the fallback
        assertThat(stored.get("level")).isIn("LOW", "MEDIUM", "HIGH");

        tasks.advance(anna, task);
        tasks.advance(anna, task); // personal task: IN_PROGRESS -> DONE

        assertThat(risks(task)).isEmpty();
    }

    @Test
    void should_notScore_when_taskHasNoDeadline() {
        long task = tasks.createPersonal(anna, new CreatePersonalTaskCommand("Без срока", null, null, null));

        assertThat(risks(task)).isEmpty();
    }

    private Map<String, Object> riskOf(long task) {
        List<Map<String, Object>> found = risks(task);
        assertThat(found).hasSize(1);
        return found.getFirst();
    }

    private List<Map<String, Object>> risks(long task) {
        return jdbc.sql("""
                        select r.level, r.scorer from task_risk_scores r
                        join task_assignments a on a.id = r.assignment_id where a.task_id = :task""").param("task", task).query().listOfRows();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
