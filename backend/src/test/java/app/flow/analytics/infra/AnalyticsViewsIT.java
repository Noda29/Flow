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
    private long room;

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
                        "attendance_rate_30d",
                        "recent_absent_count",
                        "rework_count",
                        "lessons_until_deadline",
                        "course_past_score_ratio",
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
        assertThat(number(row, "attendance_rate_30d")).isEqualTo(1.0);
        assertThat(number(row, "recent_absent_count")).isZero();
        assertThat(number(row, "rework_count")).isZero();
        assertThat(number(row, "lessons_until_deadline")).isZero();
        assertThat(number(row, "course_past_score_ratio")).isEqualTo(1.0);
        assertThat(row.get("missed_deadline")).isNull();
    }

    @Test
    void should_computeAttendanceBeforeCutoffOnly_when_marksExist() {
        mark(lesson("now() - interval '2 days'"), anna, "PRESENT");
        mark(lesson("now() - interval '5 days'"), anna, "LATE");
        mark(lesson("now() - interval '10 days'"), anna, "ABSENT");
        mark(lesson("now() - interval '12 days'"), anna, "ABSENT");
        mark(lesson("now() - interval '20 days'"), anna, "EXCUSED"); // not counted either way
        mark(lesson("now() - interval '40 days'"), anna, "ABSENT"); // outside the 30-day window
        mark(lesson("now() - interval '3 days'"), boris, "ABSENT"); // another student

        long open = assign(teacherTask("now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        // Deadline 8 days ago: its window is [-38 d, -8 d), so the PRESENT and LATE marks above are its future.
        long past = assign(teacherTask("now() - interval '15 days'", "now() - interval '8 days'", null, "1"), anna);

        Map<String, Object> openRow = features(open);
        assertThat(number(openRow, "attendance_rate_30d")).isCloseTo(0.5, within(1e-9)); // 2 of 4
        assertThat(number(openRow, "recent_absent_count")).isEqualTo(2.0);
        Map<String, Object> pastRow = features(past);
        assertThat(number(pastRow, "attendance_rate_30d")).isZero(); // 0 of 2 (ABSENT, ABSENT)
        assertThat(number(pastRow, "recent_absent_count")).isEqualTo(2.0);
    }

    @Test
    void should_countReworkUpToCutoff_when_workSentBack() {
        long open = assign(teacherTask("now() - interval '3 days'", "now() + interval '2 days'", null, "1"), anna);
        sendBackTwice(open);
        long past = assign(teacherTask("now() - interval '5 days'", "now() - interval '1 day'", null, "1"), anna);
        sendBackTwice(past);
        // One return happened before the deadline, the other one only now (after it).
        jdbc.sql("""
                        update task_status_history set changed_at = now() - interval '2 days'
                        where id = (select min(id) from task_status_history
                                    where assignment_id = :id and from_status = 'SUBMITTED' and to_status = 'IN_PROGRESS')""").param("id", past).update();

        assertThat(number(features(open), "rework_count")).isEqualTo(2.0);
        assertThat(number(features(past), "rework_count")).isEqualTo(1.0);
    }

    @Test
    void should_countGroupLessonsUntilDeadline_when_deadlineAhead() {
        lesson("now() - interval '1 day'"); // already over
        lesson("now() + interval '1 day'");
        lesson("now() + interval '1 day 3 hours'");
        lesson("now() + interval '4 days'"); // after the deadline
        long otherGroup = id("insert into study_groups (code) values ('D-23-1') returning id");
        lesson(courseOf(otherGroup, "Математика"), otherGroup, "now() + interval '1 day 6 hours'"); // not Anna's group

        long open = assign(teacherTask("now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        long overdue = assign(teacherTask("now() - interval '3 days'", "now() - interval '1 hour'", null, "1"), anna);

        assertThat(number(features(open), "lessons_until_deadline")).isEqualTo(2.0);
        assertThat(number(features(overdue), "lessons_until_deadline")).isZero();
    }

    @Test
    void should_scorePerCourseWithFallback_when_computingCourseHistory() {
        long databases = courseOf(group, "Базы данных");
        long english = courseOf(group, "Английский");
        scored(course, "now() - interval '5 days'", 6); // web: 6 of 10
        scored(databases, "now() - interval '4 days'", 10); // databases: 10 of 10

        long web =
                assign(teacherTask(course, "now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        long db = assign(
                teacherTask(databases, "now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        long newCourse =
                assign(teacherTask(english, "now() - interval '1 day'", "now() + interval '2 days'", null, "1"), anna);
        long personal = assign(personalTask(anna, "now() + interval '2 days'"), anna);

        assertThat(number(features(web), "past_score_ratio")).isCloseTo(0.8, within(1e-9));
        assertThat(number(features(web), "course_past_score_ratio")).isCloseTo(0.6, within(1e-9));
        assertThat(number(features(db), "course_past_score_ratio")).isCloseTo(1.0, within(1e-9));
        // No history in this course / no course at all: the overall ratio.
        assertThat(number(features(newCourse), "course_past_score_ratio")).isCloseTo(0.8, within(1e-9));
        assertThat(number(features(personal), "course_past_score_ratio")).isCloseTo(0.8, within(1e-9));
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
        return teacherTask(course, createdAt, deadline, maxScore, weight);
    }

    private long teacherTask(long courseId, String createdAt, String deadline, String maxScore, String weight) {
        return id(("insert into tasks (kind, title, author_id, course_offering_id, deadline, created_at, max_score, "
                        + "weight) values ('TEACHER', 'Задача', %d, %d, %s, %s, %s, %s) returning id")
                .formatted(teacher, courseId, deadline, createdAt, maxScore == null ? "null" : maxScore, weight));
    }

    /** A course of the same teacher for {@code groupId} in a new subject. */
    private long courseOf(long groupId, String subjectName) {
        long subject = id("insert into subjects (name) values ('%s') returning id".formatted(subjectName));
        return id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(groupId, subject, teacher));
    }

    /** An accepted assignment of Anna, scored {@code score} of 10, whose deadline already passed. */
    private void scored(long courseId, String deadline, int score) {
        long assignment = assign(teacherTask(courseId, "now() - interval '10 days'", deadline, "10", "1"), anna);
        accept(assignment);
        jdbc.sql("update task_assignments set score = :score where id = :id")
                .param("score", score)
                .param("id", assignment)
                .update();
    }

    /** A 90-minute lecture of the main course (Anna's and Boris's group). */
    private long lesson(String startsAt) {
        return lesson(course, group, startsAt);
    }

    private long lesson(long courseId, long groupId, String startsAt) {
        if (room == 0) {
            room = id("insert into rooms (code) values ('A-101') returning id");
        }
        return id(("insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, starts_at, "
                        + "ends_at) values ('LECTURE', %d, %d, %d, %d, %s, %s + interval '90 minutes') returning id")
                .formatted(courseId, groupId, teacher, room, startsAt, startsAt));
    }

    private void mark(long lesson, long student, String status) {
        jdbc.sql("insert into attendance_records (lesson_id, student_id, status, marked_by) "
                        + "values (:lesson, :student, :status, :teacher)")
                .param("lesson", lesson)
                .param("student", student)
                .param("status", status)
                .param("teacher", teacher)
                .update();
    }

    /** TODO -> IN_PROGRESS -> SUBMITTED -> back to IN_PROGRESS, twice. */
    private void sendBackTwice(long assignment) {
        setStatus(assignment, "IN_PROGRESS");
        for (int i = 0; i < 2; i++) {
            setStatus(assignment, "SUBMITTED");
            setStatus(assignment, "IN_PROGRESS");
        }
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
