package app.flow.demo;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.TestcontainersConfiguration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * The demo profile seeds a complete college on startup. Own profile set = own Spring context and own PostgreSQL
 * container, so the demo data never leaks into the other ITs.
 *
 * <p>The admin properties stand in for {@code FLOW_ADMIN_EMAIL} / {@code FLOW_ADMIN_PASSWORD} (the {@code test}
 * profile blanks them, and inline test properties take precedence over it).
 */
@SpringBootTest(
        properties = {
            "flow.bootstrap.admin.email=" + DemoSeedIT.ADMIN_EMAIL,
            "flow.bootstrap.admin.password=admin-password-1"
        })
@ActiveProfiles({"test", "demo"})
@Import(TestcontainersConfiguration.class)
class DemoSeedIT {

    static final String ADMIN_EMAIL = "admin@flow.local";

    /** Curator, three teachers, eight students. */
    private static final long DEMO_USERS = 12;

    /** The previous week, the current one and four weeks ahead. */
    private static final long SEEDED_WEEKS = DemoDataSeeder.WEEKS_BEFORE + 1L + DemoDataSeeder.WEEKS_AFTER;

    /** Aidar teaches six of the ten weekly pairs (databases and OOP). */
    private static final long AIDAR_LESSONS_PER_WEEK = 6;

    private static final List<String> HONOUR_STUDENTS =
            List.of("eldar@flow.edu", "begaim@flow.edu", "daudbek@flow.edu", "azamat@flow.edu");

    private static final List<String> TABLES = List.of(
            "study_groups",
            "users",
            "subjects",
            "rooms",
            "course_offerings",
            "lessons",
            "course_materials",
            "payment_entries",
            "tasks",
            "task_assignments",
            "task_status_history",
            "notes",
            "posts",
            "post_likes",
            "follows",
            "calendar_events");

    private final DemoDataSeeder seeder;
    private final JdbcClient jdbc;

    @Autowired
    DemoSeedIT(DemoDataSeeder seeder, JdbcClient jdbc) {
        this.seeder = seeder;
        this.jdbc = jdbc;
    }

    @Test
    void should_seedDemoCollege_when_applicationStartsWithDemoProfile() {
        assertThat(count("SELECT count(*) FROM study_groups WHERE code = 'D-23-2'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM users WHERE email LIKE '%@flow.edu'"))
                .isEqualTo(DEMO_USERS);
        assertThat(count("SELECT count(*) FROM course_offerings")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM lessons")).isEqualTo(SEEDED_WEEKS * DemoDataSeeder.LESSONS_PER_WEEK);
        assertThat(count("SELECT count(*) FROM course_materials")).isEqualTo(9);
        assertThat(count("SELECT count(*) FROM payment_entries WHERE kind = 'CHARGE'"))
                .isEqualTo(8);
        assertThat(count("SELECT count(*) FROM payment_entries WHERE kind = 'PAYMENT'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM tasks")).isBetween(12L, 15L);
        assertThat(count("SELECT count(*) FROM notes")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM posts")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM calendar_events")).isEqualTo(2);
    }

    @Test
    void should_markEveryStartedLessonForEveryStudent_when_seeded() {
        // Lessons that had started when the seeder ran (not "now": a lesson may start while the tests run).
        long started = count("""
                SELECT count(*) FROM lessons
                WHERE starts_at <= (SELECT max(created_at) FROM attendance_records)""");
        long students = count("SELECT count(*) FROM users WHERE role = 'STUDENT' AND email LIKE '%@flow.edu'");

        // The previous week has always started, so there is always something to show.
        assertThat(started).isGreaterThanOrEqualTo(DemoDataSeeder.LESSONS_PER_WEEK);
        assertThat(count("SELECT count(*) FROM attendance_records")).isEqualTo(started * students);
        assertThat(count("SELECT count(*) FROM attendance_records WHERE status <> 'PRESENT'"))
                .isPositive();
        // The main demo student has at least one absence: the percentage is below 100.
        assertThat(count("""
                        SELECT count(*) FROM attendance_records a JOIN users u ON u.id = a.student_id
                        WHERE u.email = 'student@flow.edu' AND a.status = 'ABSENT'""")).isPositive();
    }

    @Test
    void should_createBothDemoUsersAndAdmin_when_adminConfiguredWithDemoProfile() {
        // Issue #28: the demo seeder fills users first, the admin must still be bootstrapped.
        assertThat(count("SELECT count(*) FROM users WHERE email LIKE '%@flow.edu'"))
                .isEqualTo(DEMO_USERS);
        assertThat(jdbc.sql("SELECT email FROM users WHERE role = 'ADMIN'")
                        .query(String.class)
                        .list())
                .containsExactly(ADMIN_EMAIL);
    }

    @Test
    void should_coverEveryTaskKindAndStatus_when_seeded() {
        assertThat(jdbc.sql("SELECT DISTINCT kind FROM tasks")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("PERSONAL", "TEACHER", "GROUP");
        assertThat(jdbc.sql("SELECT DISTINCT status FROM task_assignments")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("TODO", "IN_PROGRESS", "SUBMITTED", "DONE");
        assertThat(count("SELECT count(*) FROM task_assignments WHERE score IS NOT NULL"))
                .isPositive();
    }

    @Test
    void should_scoreEveryOpenAssignment_when_tasksSeeded() {
        long open = count("""
                SELECT count(*) FROM task_assignments a JOIN tasks t ON t.id = a.task_id
                WHERE a.status <> 'DONE' AND t.deadline IS NOT NULL""");

        assertThat(open).isPositive();
        assertThat(count("SELECT count(*) FROM task_risk_scores")).isEqualTo(open);
    }

    @Test
    void should_assignNamedCurator_when_seeded() {
        assertThat(jdbc.sql("""
                        SELECT u.full_name FROM study_groups g JOIN users u ON u.id = g.curator_id
                        WHERE g.code = 'D-23-2' AND u.email = 'curator@flow.edu' AND u.role = 'CURATOR'""").query(String.class).single()).isEqualTo("Нуриза Эльбакиева");
    }

    @Test
    void should_letAidarTeachDatabasesAndOop_when_seeded() {
        List<String> subjects = jdbc.sql("""
                        SELECT s.name FROM course_offerings co
                        JOIN subjects s ON s.id = co.subject_id
                        JOIN users u ON u.id = co.teacher_id
                        WHERE u.email = 'aidar@flow.edu' AND u.role = 'TEACHER' AND u.full_name = 'Айдар Асакеев'""").query(String.class).list();

        assertThat(subjects).containsExactlyInAnyOrder("Базы данных", "Объектно-ориентированное программирование");
        assertThat(count("""
                        SELECT count(*) FROM lessons l JOIN users u ON u.id = l.teacher_id
                        WHERE u.email = 'aidar@flow.edu'""")).isEqualTo(SEEDED_WEEKS * AIDAR_LESSONS_PER_WEEK);
    }

    @Test
    void should_scheduleFromPreviousWeekToFourWeeksAhead_when_seeded() {
        // Days after seeding the timetable must not run dry (issue: demo data drifted before the defence).
        assertThat(count("""
                        SELECT count(DISTINCT date_trunc('week', starts_at AT TIME ZONE 'Asia/Bishkek'))
                        FROM lessons""")).isEqualTo(SEEDED_WEEKS);
        assertThat(count("SELECT count(*) FROM lessons WHERE starts_at < now() - interval '6 days'"))
                .isPositive();
        assertThat(count("SELECT count(*) FROM lessons WHERE starts_at > now() + interval '3 weeks'"))
                .isPositive();
        assertThat(count("SELECT count(*) FROM lessons WHERE lesson_type = 'EXAM'"))
                .isEqualTo(1);
    }

    @Test
    void should_placeNewStudentsInDemoGroup_when_seeded() {
        assertThat(jdbc.sql("""
                        SELECT u.email FROM users u JOIN study_groups g ON g.id = u.group_id
                        WHERE g.code = 'D-23-2' AND u.role = 'STUDENT'""").query(String.class).list())
                .contains("student@flow.edu")
                .containsAll(HONOUR_STUDENTS)
                .hasSize(8);
    }

    @Test
    void should_giveHonourStudentsFullScoreInEverySubject_when_seeded() {
        // Per student and subject: share of done assignments and average score ratio, both in percent.
        Map<String, String> perSubject = jdbc
                .sql("""
                        SELECT u.email || ' / ' || s.name AS cell,
                               round(100.0 * count(*) FILTER (WHERE a.status = 'DONE') / count(*), 2) || ' / '
                                   || round(100 * avg(a.score / t.max_score), 2) AS result
                        FROM task_assignments a
                        JOIN users u ON u.id = a.student_id
                        JOIN tasks t ON t.id = a.task_id
                        JOIN course_offerings co ON co.id = t.course_offering_id
                        JOIN subjects s ON s.id = co.subject_id
                        WHERE u.email IN (:emails)
                        GROUP BY u.email, s.name""")
                .param("emails", HONOUR_STUDENTS)
                .query((rs, row) -> Map.entry(rs.getString("cell"), rs.getString("result")))
                .list()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));

        assertThat(perSubject).hasSize(HONOUR_STUDENTS.size() * 4);
        assertThat(perSubject.values()).containsOnly("100.00 / 100.00");
    }

    @Test
    void should_passHonourAssignmentsThroughEveryStatus_when_seeded() {
        // TODO, IN_PROGRESS, SUBMITTED, DONE: four history rows per assignment, all written by the V5 trigger.
        long assignments = count("""
                SELECT count(*) FROM task_assignments a JOIN users u ON u.id = a.student_id
                WHERE u.email IN ('eldar@flow.edu', 'begaim@flow.edu', 'daudbek@flow.edu', 'azamat@flow.edu')""");
        long submittedThenDone = count("""
                SELECT count(*) FROM task_status_history h
                JOIN task_assignments a ON a.id = h.assignment_id
                JOIN users u ON u.id = a.student_id
                WHERE u.email IN ('eldar@flow.edu', 'begaim@flow.edu', 'daudbek@flow.edu', 'azamat@flow.edu')
                  AND h.from_status = 'SUBMITTED' AND h.to_status = 'DONE'""");

        assertThat(assignments).isEqualTo(12L * HONOUR_STUDENTS.size());
        assertThat(submittedThenDone).isEqualTo(assignments);
    }

    @Test
    void should_keepOpenDeadlinesForMainStudent_when_seeded() {
        assertThat(count("""
                        SELECT count(*) FROM task_assignments a JOIN users u ON u.id = a.student_id
                        WHERE u.email = 'student@flow.edu' AND a.status <> 'DONE'""")).isPositive();
    }

    @Test
    void should_changeNothing_when_seededAgain() {
        Map<String, Long> before = snapshot();

        boolean created = seeder.seed();

        assertThat(created).isFalse();
        assertThat(snapshot()).isEqualTo(before);
    }

    private Map<String, Long> snapshot() {
        Map<String, Long> counts = new LinkedHashMap<>();
        TABLES.forEach(table -> counts.put(table, count("SELECT count(*) FROM " + table)));
        return counts;
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
