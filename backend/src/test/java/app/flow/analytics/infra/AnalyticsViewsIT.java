package app.flow.analytics.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import app.flow.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * V7 views on known data. Times are written relative to {@code now()}, which is fixed for the whole test
 * transaction, so every expected number is exact.
 */
@IntegrationTest
@Transactional
class AnalyticsViewsIT {

    private final JdbcClient jdbc;

    private long anna;
    private long boris;
    private long teacher;
    private long course;
    private long group;

    @Autowired
    AnalyticsViewsIT(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        boris = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'boris@flow.kg', 'x', 'Борис', %d) returning id")
                .formatted(group));
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        long subject = id("insert into subjects (name) values ('Веб-разработка') returning id");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
    }

    // --- v_task_features ------------------------------------------------------------------------------------------

    @Test
    void should_keepFeatureColumnsInContractOrder_when_viewDescribed() {
        List<String> columns = jdbc.sql("""
                        select column_name from information_schema.columns
                        where table_name = 'v_task_features' order by ordinal_position""").query(String.class).list();

        assertThat(columns)
                .containsExactly(
                        "assignment_id",
                        "task_id",
                        "student_id",
                        "deadline",
                        "days_given",
                        "hours_left",
                        "status_rank",
                        "hours_in_status",
                        "is_group",
                        "is_graded",
                        "weight",
                        "parallel_load",
                        "past_late_ratio",
                        "past_score_ratio",
                        "missed_deadline");
    }

    @Test
    void should_computeTaskFeatures_when_openTaskWithoutHistory() {
        long task = teacherTask("now() - interval '3 days'", "now() + interval '2 days'", "10", "2");
        long assignment = assign(task, anna);

        Map<String, Object> row = features(assignment);

        assertThat(number(row, "days_given")).isCloseTo(5.0, within(1e-9));
        assertThat(number(row, "hours_left")).isCloseTo(48.0, within(1e-9));
        assertThat(number(row, "status_rank")).isZero();
        assertThat(number(row, "hours_in_status")).isZero();
        assertThat(number(row, "is_group")).isZero();
        assertThat(number(row, "is_graded")).isEqualTo(1.0);
        assertThat(number(row, "weight")).isEqualTo(2.0);
        assertThat(number(row, "parallel_load")).isZero();
        assertThat(number(row, "past_late_ratio")).isZero();
        assertThat(number(row, "past_score_ratio")).isEqualTo(1.0);
        assertThat(row.get("missed_deadline")).isNull();
    }

    @Test
    void should_countOnlyOpenNearbyDeadlines_when_computingParallelLoad() {
        long current = assign(teacherTask("now() - interval '1 day'", "now() + interval '5 days'", null, "1"), anna);
        assign(teacherTask("now() - interval '1 day'", "now() + interval '7 days'", null, "1"), anna); // +2 d: counts
        assign(teacherTask("now() - interval '1 day'", "now() + interval '9 days'", null, "1"), anna); // +4 d: no
        assign(teacherTask("now() - interval '1 day'", "now() + interval '4 days'", null, "1"), boris); // other student
        long done = assign(personalTask(anna, "now() + interval '6 days'"), anna);
        setStatus(done, "IN_PROGRESS");
        setStatus(done, "DONE"); // finished: no longer a load

        assertThat(number(features(current), "parallel_load")).isEqualTo(1.0);
    }

    @Test
    void should_learnFromEarlierDeadlinesOnly_when_computingStudentHistory() {
        // On time: accepted a day before its deadline (5 days ago), 8 of 10 points.
        long onTime = assign(teacherTask("now() - interval '10 days'", "now() - interval '5 days'", "10", "1"), anna);
        accept(onTime);
        jdbc.sql("update task_assignments set score = 8 where id = :id")
                .param("id", onTime)
                .update();
        jdbc.sql("update task_status_history set changed_at = now() - interval '6 days' "
                        + "where assignment_id = :id and to_status = 'DONE'")
                .param("id", onTime)
                .update();
        // Missed: deadline 4 days ago, never done.
        assign(teacherTask("now() - interval '10 days'", "now() - interval '4 days'", null, "1"), anna);
        // Later deadline than the current row: must not count.
        assign(teacherTask("now() - interval '1 day'", "now() + interval '20 days'", null, "1"), anna);

        long current = assign(teacherTask("now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        Map<String, Object> row = features(current);

        assertThat(number(row, "past_late_ratio")).isCloseTo(0.5, within(1e-9));
        assertThat(number(row, "past_score_ratio")).isCloseTo(0.8, within(1e-9));
        assertThat(features(onTime).get("missed_deadline")).isEqualTo(0);
    }

    @Test
    void should_labelMissed_when_acceptedAfterDeadlineOrOverdue() {
        long late = assign(teacherTask("now() - interval '3 days'", "now() - interval '1 day'", null, "1"), anna);
        accept(late); // accepted now, a day late
        long overdue = assign(teacherTask("now() - interval '3 days'", "now() - interval '1 hour'", null, "1"), anna);

        assertThat(features(late).get("missed_deadline")).isEqualTo(1);
        assertThat(number(features(late), "status_rank")).isEqualTo(3.0);
        assertThat(features(overdue).get("missed_deadline")).isEqualTo(1);
        assertThat(number(features(overdue), "hours_left")).isCloseTo(-1.0, within(1e-9));
    }

    @Test
    void should_skipTasksWithoutDeadline_when_buildingFeatures() {
        long noDeadline = assign(personalTask(anna, null), anna);

        assertThat(jdbc.sql("select count(*) from v_task_features where assignment_id = :id")
                        .param("id", noDeadline)
                        .query(Long.class)
                        .single())
                .isZero();
    }

    // --- v_calendar_items -----------------------------------------------------------------------------------------

    @Test
    void should_listLessonsAndDeadlinesPerAssignment_when_readingCalendar() {
        long room = id("insert into rooms (code) values ('209') returning id");
        long lesson = id(("insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, "
                        + "starts_at, ends_at) values ('LECTURE', %d, %d, %d, %d, now(), now() + interval '90 minutes') "
                        + "returning id")
                .formatted(course, group, teacher, room));
        long task = teacherTask("now() - interval '1 day'", "now() + interval '1 day'", null, "1");
        assign(task, anna);
        assign(task, boris);
        assign(personalTask(anna, null), anna); // no deadline: not in the calendar

        List<Map<String, Object>> items = jdbc.sql(
                        "select item_type, source_id, title, subtype, group_id, teacher_id, student_id, author_id "
                                + "from v_calendar_items order by item_type, student_id")
                .query()
                .listOfRows();

        assertThat(items).hasSize(3);
        assertThat(items.get(0))
                .containsEntry("item_type", "LESSON")
                .containsEntry("source_id", lesson)
                .containsEntry("title", "Веб-разработка")
                .containsEntry("subtype", "LECTURE")
                .containsEntry("group_id", group)
                .containsEntry("teacher_id", teacher);
        assertThat(items.subList(1, 3))
                .allSatisfy(item -> assertThat(item)
                        .containsEntry("item_type", "TASK_DEADLINE")
                        .containsEntry("source_id", task)
                        .containsEntry("author_id", teacher))
                .extracting(item -> item.get("student_id"))
                .containsExactly(anna, boris);
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    private long teacherTask(String createdAt, String deadline, String maxScore, String weight) {
        return id(("insert into tasks (kind, title, author_id, course_offering_id, deadline, created_at, max_score, "
                        + "weight) values ('TEACHER', 'Задача', %d, %d, %s, %s, %s, %s) returning id")
                .formatted(teacher, course, deadline, createdAt, maxScore == null ? "null" : maxScore, weight));
    }

    private long personalTask(long student, String deadline) {
        return id(("insert into tasks (kind, title, author_id, deadline, created_at) "
                        + "values ('PERSONAL', 'Своё', %d, %s, now() - interval '1 day') returning id")
                .formatted(student, deadline == null ? "null" : deadline));
    }

    private long assign(long task, long student) {
        return id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(task, student));
    }

    /** TODO -> IN_PROGRESS -> SUBMITTED -> DONE of a reviewed task, one UPDATE per step (the trigger checks each). */
    private void accept(long assignment) {
        setStatus(assignment, "IN_PROGRESS");
        setStatus(assignment, "SUBMITTED");
        setStatus(assignment, "DONE");
    }

    private void setStatus(long assignment, String status) {
        jdbc.sql("update task_assignments set status = :status where id = :id")
                .param("status", status)
                .param("id", assignment)
                .update();
    }

    private Map<String, Object> features(long assignment) {
        return jdbc.sql("select * from v_task_features where assignment_id = :id")
                .param("id", assignment)
                .query()
                .singleRow();
    }

    private static double number(Map<String, Object> row, String column) {
        return ((Number) row.get(column)).doubleValue();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
