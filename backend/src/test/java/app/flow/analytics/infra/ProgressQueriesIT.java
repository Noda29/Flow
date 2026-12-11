package app.flow.analytics.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.analytics.domain.CourseProgress;
import app.flow.analytics.domain.DayLoad;
import app.flow.analytics.domain.MonthProgress;
import app.flow.analytics.domain.ProgressQueries;
import app.flow.analytics.domain.WeekTrend;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Every query of {@link ProgressQueries} on known data, in the college time zone (UTC+6, no DST). */
@IntegrationTest
@Transactional
class ProgressQueriesIT {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");

    private final ProgressQueries queries;
    private final JdbcClient jdbc;

    private long group;
    private long anna;
    private long boris;
    private long teacher;
    private long ux;
    private long english;

    @Autowired
    ProgressQueriesIT(ProgressQueries queries, JdbcClient jdbc) {
        this.queries = queries;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = student("anna@flow.kg");
        boris = student("boris@flow.kg");
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        ux = course("UX-UI");
        english = course("Английский язык");
    }

    // --- month ----------------------------------------------------------------------------------------------------

    @Test
    void should_countDueAndDoneInLocalMonth_when_deadlinesNearMonthBorders() {
        accept(assign(task(ux, "2025-03-10T10:00:00Z"), anna));
        assign(task(ux, "2025-03-20T10:00:00Z"), anna);
        assign(task(ux, "2025-02-28T19:00:00Z"), anna); // 01:00 on 1 March in Bishkek
        assign(task(ux, "2025-03-31T20:00:00Z"), anna); // 02:00 on 1 April in Bishkek
        assign(task(ux, "2025-03-15T10:00:00Z"), boris); // somebody else

        MonthProgress march = queries.monthProgress(anna, YearMonth.of(2025, 3), BISHKEK);

        assertThat(march).isEqualTo(new MonthProgress(YearMonth.of(2025, 3), 1, 3));
        assertThat(march.percent()).isEqualTo(33);
        assertThat(queries.monthProgress(anna, YearMonth.of(2025, 4), BISHKEK).total())
                .isEqualTo(1);
    }

    @Test
    void should_returnZeroOfZero_when_nothingDue() {
        assertThat(queries.monthProgress(anna, YearMonth.of(2025, 3), BISHKEK))
                .isEqualTo(new MonthProgress(YearMonth.of(2025, 3), 0, 0));
    }

    // --- week -----------------------------------------------------------------------------------------------------

    @Test
    void should_returnSevenLocalDaysWithZeros_when_countingWeekLoad() {
        assign(task(ux, "2025-03-10T10:00:00Z"), anna); // Monday
        assign(task(ux, "2025-03-09T19:00:00Z"), anna); // Monday 01:00 in Bishkek, Sunday in UTC
        assign(task(ux, "2025-03-12T05:00:00Z"), anna); // Wednesday
        assign(task(english, "2025-03-12T09:00:00Z"), anna); // Wednesday
        assign(task(ux, "2025-03-16T19:00:00Z"), anna); // next Monday in Bishkek

        List<DayLoad> week = queries.weekLoad(anna, LocalDate.of(2025, 3, 10), BISHKEK);

        assertThat(week).extracting(DayLoad::due).containsExactly(2, 0, 2, 0, 0, 0, 0);
        assertThat(week.getFirst().day()).isEqualTo(LocalDate.of(2025, 3, 10));
        assertThat(week.getLast().day()).isEqualTo(LocalDate.of(2025, 3, 16));
    }

    // --- trend ----------------------------------------------------------------------------------------------------

    @Test
    void should_accumulateOnTimeWorkAndCompareWeeks_when_buildingTrend() {
        acceptOnTime(assign(task(ux, "2025-03-05T10:00:00Z"), anna)); // week of 3 March: on time
        acceptOnTime(assign(task(ux, "2025-03-11T10:00:00Z"), anna)); // week of 10 March: on time
        assign(task(ux, "2025-03-13T10:00:00Z"), anna); // week of 10 March: never done -> missed

        List<WeekTrend> trend = queries.weeklyTrend(anna, LocalDate.of(2025, 3, 3), LocalDate.of(2025, 3, 17), BISHKEK);

        assertThat(trend)
                .containsExactly(
                        new WeekTrend(LocalDate.of(2025, 3, 3), 1, 1, 1, null),
                        new WeekTrend(LocalDate.of(2025, 3, 10), 2, 1, 2, 0),
                        new WeekTrend(LocalDate.of(2025, 3, 17), 0, 0, 2, -1));
    }

    @Test
    void should_notCountLateAcceptance_when_buildingTrend() {
        accept(assign(task(ux, "2025-03-05T10:00:00Z"), anna)); // accepted now: long after the deadline

        assertThat(queries.weeklyTrend(anna, LocalDate.of(2025, 3, 3), LocalDate.of(2025, 3, 3), BISHKEK))
                .containsExactly(new WeekTrend(LocalDate.of(2025, 3, 3), 1, 0, 0, null));
    }

    // --- courses --------------------------------------------------------------------------------------------------

    @Test
    void should_compareStudentWithGroupAverage_when_listingCourses() {
        score(assign(task(ux, "2025-03-05T10:00:00Z", "10"), anna), "8");
        score(assign(task(ux, "2025-03-06T10:00:00Z", "10"), anna), "6");
        score(assign(task(ux, "2025-03-05T12:00:00Z", "10"), boris), "10");
        assign(task(ux, "2025-03-07T10:00:00Z", null), boris); // open, not scored
        id(("insert into tasks (kind, title, author_id, course_offering_id, created_at) "
                        + "values ('PERSONAL', 'Своё', %d, %d, '2025-01-01T00:00:00Z') returning id")
                .formatted(anna, ux)); // personal tasks do not count

        List<CourseProgress> courses = queries.courseProgress(anna, group);

        // Latin sorts before Cyrillic: UX-UI, then Английский язык.
        assertThat(courses)
                .containsExactly(
                        new CourseProgress(ux, "UX-UI", 2, 2, new BigDecimal("70.00"), new BigDecimal("85.00")),
                        new CourseProgress(english, "Английский язык", 0, 0, null, null));
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    private long task(long course, String deadline) {
        return task(course, deadline, null);
    }

    private long task(long course, String deadline, String maxScore) {
        return id(("insert into tasks (kind, title, author_id, course_offering_id, deadline, created_at, max_score, "
                        + "weight) values ('TEACHER', 'Задача', %d, %d, '%s', '2025-01-01T00:00:00Z', %s, 1) "
                        + "returning id")
                .formatted(teacher, course, deadline, maxScore == null ? "null" : maxScore));
    }

    private long assign(long task, long student) {
        return id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(task, student));
    }

    /** One UPDATE per step: the trigger checks every transition. */
    private void accept(long assignment) {
        for (String status : List.of("IN_PROGRESS", "SUBMITTED", "DONE")) {
            jdbc.sql("update task_assignments set status = :s where id = :id")
                    .param("s", status)
                    .param("id", assignment)
                    .update();
        }
    }

    /** Accepted, with the acceptance moved to a day before the deadline. */
    private void acceptOnTime(long assignment) {
        accept(assignment);
        jdbc.sql("""
                        update task_status_history h set changed_at = t.deadline - interval '1 day'
                        from task_assignments a join tasks t on t.id = a.task_id
                        where h.assignment_id = a.id and a.id = :id and h.to_status = 'DONE'""").param("id", assignment).update();
    }

    private void score(long assignment, String score) {
        accept(assignment);
        jdbc.sql("update task_assignments set score = " + score + " where id = :id")
                .param("id", assignment)
                .update();
    }

    private long student(String email) {
        return id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', '%s', 'x', 'Студент', %d) returning id")
                .formatted(email, group));
    }

    private long course(String subject) {
        long subjectId = jdbc.sql("insert into subjects (name) values (:n) returning id")
                .param("n", subject)
                .query(Long.class)
                .single();
        return id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subjectId, teacher));
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
