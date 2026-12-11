package app.flow.tasks.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.tasks.domain.TaskDraft;
import app.flow.tasks.domain.TaskFactory;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * The transition matrix exists twice: in {@link TaskStatus} and in the V5 trigger. This test tries every pair of
 * different statuses for every task kind against the real trigger and checks that Java and PostgreSQL agree.
 */
@IntegrationTest
@Transactional
class TaskStatusTransitionIT {

    /** Which kinds a teacher reviews, asked from the real subtypes and compared with the database function below. */
    private static final Map<String, Boolean> REVIEW_BY_KIND = reviewRuleOfSubtypes();

    private final JdbcClient jdbc;

    private long student;
    private long teacher;
    private long course;

    @Autowired
    TaskStatusTransitionIT(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long subject = id("insert into subjects (name) values ('UX-UI') returning id");
        student = id("""
                insert into users (role, email, password_hash, full_name, group_id)
                values ('STUDENT', 's@flow.kg', 'x', 'Студент', %d) returning id""".formatted(group));
        teacher = id("""
                insert into users (role, email, password_hash, full_name, department)
                values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id""");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
    }

    static List<Arguments> everyTransitionForEveryKind() {
        List<Arguments> all = new ArrayList<>();
        for (String kind : REVIEW_BY_KIND.keySet()) {
            for (TaskStatus from : TaskStatus.values()) {
                for (TaskStatus to : TaskStatus.values()) {
                    if (from != to) {
                        all.add(Arguments.of(kind, from, to));
                    }
                }
            }
        }
        return all;
    }

    @ParameterizedTest(name = "{0}: {1} → {2}")
    @MethodSource("everyTransitionForEveryKind")
    void should_agreeWithJava_when_triggerChecksTransition(String kind, TaskStatus from, TaskStatus to) {
        long assignment = assignmentIn(kind, from);
        boolean javaAllows = from.canTransitionTo(to, REVIEW_BY_KIND.get(kind));

        if (javaAllows) {
            assertThatCode(() -> setStatus(assignment, to)).doesNotThrowAnyException();
            assertThat(lastHistoryEntry(assignment)).isEqualTo(from + "→" + to);
        } else {
            assertThatThrownBy(() -> setStatus(assignment, to))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("illegal task status transition");
        }
    }

    @Test
    void should_matchJavaReviewRule_when_askingDatabaseByKind() {
        REVIEW_BY_KIND.forEach((kind, review) -> assertThat(jdbc.sql("select task_kind_requires_review(:kind)")
                        .param("kind", kind)
                        .query(Boolean.class)
                        .single())
                .as(kind)
                .isEqualTo(review));
    }

    @Test
    void should_recordWholePathInOrder_when_teacherTaskGoesThroughReview() {
        long assignment = newAssignment("TEACHER");
        setStatus(assignment, TaskStatus.IN_PROGRESS);
        setStatus(assignment, TaskStatus.SUBMITTED);
        setStatus(assignment, TaskStatus.IN_PROGRESS);
        setStatus(assignment, TaskStatus.SUBMITTED);
        setStatus(assignment, TaskStatus.DONE);

        assertThat(history(assignment))
                .containsExactly(
                        "null→TODO",
                        "TODO→IN_PROGRESS",
                        "IN_PROGRESS→SUBMITTED",
                        "SUBMITTED→IN_PROGRESS",
                        "IN_PROGRESS→SUBMITTED",
                        "SUBMITTED→DONE");
    }

    @Test
    void should_writeNoHistory_when_statusUpdatedToSameValue() {
        long assignment = newAssignment("PERSONAL");

        setStatus(assignment, TaskStatus.TODO);

        assertThat(history(assignment)).containsExactly("null→TODO");
    }

    @Test
    void should_rejectInsert_when_assignmentDoesNotStartInTodo() {
        long task = newTask("PERSONAL");

        assertThatThrownBy(() -> jdbc.sql("""
                        insert into task_assignments (task_id, student_id, status) values (:task, :student, 'DONE')""")
                        .param("task", task)
                        .param("student", student)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("must start in TODO");
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    /**
     * An assignment already standing in {@code status}. The status is placed with the check trigger switched off (the
     * DDL is rolled back with the test transaction), so even states the matrix cannot reach can be tested from.
     */
    private long assignmentIn(String kind, TaskStatus status) {
        long assignment = newAssignment(kind);
        jdbc.sql("alter table task_assignments disable trigger trg_task_assignments_check_status")
                .update();
        setStatus(assignment, status);
        jdbc.sql("alter table task_assignments enable trigger trg_task_assignments_check_status")
                .update();
        return assignment;
    }

    private long newAssignment(String kind) {
        return id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(newTask(kind), student));
    }

    private long newTask(String kind) {
        boolean personal = kind.equals("PERSONAL");
        return jdbc.sql("""
                        insert into tasks (kind, title, author_id, course_offering_id, deadline, weight)
                        values (:kind, 'Задача', :author, :course, :deadline, :weight) returning id""")
                .param("kind", kind)
                .param("author", personal ? student : teacher)
                .param("course", personal ? null : course)
                .param("deadline", personal ? null : OffsetDateTime.parse("2026-05-30T18:00:00+06:00"))
                .param("weight", personal ? null : BigDecimal.ONE)
                .query(Long.class)
                .single();
    }

    private void setStatus(long assignment, TaskStatus status) {
        jdbc.sql("update task_assignments set status = :status where id = :id")
                .param("status", status.name())
                .param("id", assignment)
                .update();
    }

    private List<String> history(long assignment) {
        return jdbc.sql("""
                        select coalesce(from_status, 'null') || '→' || to_status from task_status_history
                        where assignment_id = :id order by id""").param("id", assignment).query(String.class).list();
    }

    private String lastHistoryEntry(long assignment) {
        List<String> all = history(assignment);
        return all.getLast();
    }

    private static Map<String, Boolean> reviewRuleOfSubtypes() {
        Instant now = Instant.parse("2026-12-11T09:00:00Z");
        Instant deadline = now.plusSeconds(86_400);
        TaskFactory factory = new TaskFactory();
        Map<TaskKind, TaskDraft> drafts = Map.of(
                TaskKind.PERSONAL, new TaskDraft("t", null, 1L, null, null, null, null, null, null, now),
                TaskKind.TEACHER, new TaskDraft("t", null, 2L, 3L, null, deadline, List.of(1L), null, null, now),
                TaskKind.GROUP, new TaskDraft("t", null, 2L, 3L, null, deadline, List.of(1L, 4L), null, null, now));
        Map<String, Boolean> rule = new HashMap<>();
        for (TaskKind kind : TaskKind.values()) {
            rule.put(kind.name(), factory.create(kind, drafts.get(kind)).requiresReview());
        }
        return Map.copyOf(rule);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
